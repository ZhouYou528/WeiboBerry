import os,ssl,socket,subprocess,sys,hashlib,tempfile,threading,pathlib
jdk=os.environ['BILI_JDK']+'/bin/'
baseline='--baseline' in sys.argv
jar='build/client-0.1.1.jar' if baseline else 'build/client-1.0.0.jar'
with tempfile.TemporaryDirectory() as folder:
    key=folder+'/key.pem'
    cert=folder+'/cert.pem'
    src=pathlib.Path(folder)/'Loopback.java'
    code=pathlib.Path('tests/Loopback.java').read_text()
    if baseline:code=code.replace('peer.diagnosis()', 'peer.at()').replace('Defaults.LEAF[0]', 'Defaults.LEAF[3]')
    src.write_text(code)
    subprocess.run([jdk+'javac','-cp',jar,'-d',folder,str(src)],check=True)
    for alg in ['EC','RSA']:
        args=['-newkey','ec','-pkeyopt','ec_paramgen_curve:P-256'] if alg=='EC' else ['-newkey','rsa:2048']
        subprocess.run(['openssl','req','-x509','-nodes','-days','1','-subj','/CN=localhost','-keyout',key,'-out',cert]+args,check=True,stderr=subprocess.DEVNULL)
        ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ctx.minimum_version=ctx.maximum_version=ssl.TLSVersion.TLSv1_2
        ctx.load_cert_chain(cert,key)
        pin=hashlib.sha256(ssl.PEM_cert_to_DER_cert(pathlib.Path(cert).read_text())).hexdigest()
        for approved in [True,False]:
            with socket.socket() as server:
                server.bind(('127.0.0.1',0));server.listen();server.settimeout(10)
                def serve():
                    try:
                        c,_=server.accept()
                        with ctx.wrap_socket(c,server_side=True) as sock:
                            sock.settimeout(7)
                            if sock.recv(512):sock.sendall(b'HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok')
                    except OSError as e:print(str(e)[:100])
                thread=threading.Thread(target=serve);thread.start()
                result=subprocess.run([jdk+'java','-cp',folder+':'+jar,'app.mweiboberry.Loopback',str(server.getsockname()[1]),pin if approved else '-'],capture_output=True,text=True,timeout=18)
                thread.join()
                print(alg,approved,result.stdout,result.stderr[:300])
                if baseline and (alg=='EC' or not approved):
                    assert 'Internal TLS error' in result.stdout
                else:
                    assert ('PASS' in result.stdout if approved else 'CERT PIN' in result.stdout)

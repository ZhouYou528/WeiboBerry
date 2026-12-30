package app.mweiboberry;

import java.io.*;
import java.util.Hashtable;
import java.util.Vector;
import bb88cc0cd7.bc.crypto.tls.*;
import bb88cc0cd7.bc.asn1.sec.BiliTlsCurves;
import bb88cc0cd7.bc.crypto.params.ECDomainParameters;
import bb88cc0cd7.bc.crypto.digests.SHA256Digest;
import bb88cc0cd7.bc.crypto.prng.ThreadedSeedGenerator;
import bb88cc0cd7.bc.util.Arrays;
import bb88cc0cd7.bc.util.encoders.Hex;
import bb88cc0cd7.me.security.SecureRandom;

// TLS 1.2 only. Keep the OTA destination separate from visitor traffic.
final class ApiTLS extends DefaultTlsClient implements TlsAuthentication, BiliTlsCurves.Progress {
    static final String UPDATES="raw.githubusercontent.com";
    private static final String SAMPLE_PIN="8be57550d63d668c077e57efa67a7f2be66118f3ecf5e29f92720e69e68a055a";
    private final String host;
    private static boolean allowed(String name){return UPDATES.equals(name)||Pins.valid(name);}
    ApiTLS(String host){
        if(!allowed(host))throw new IllegalArgumentException("host");
        this.host=host;
    }
    String certificateIssue;
    private String alert="", fingerprint="";
    public void notifyAlertReceived(short level,short code){
        if(level==AlertLevel.fatal)alert="peer "+code;
    }
    public void notifyAlertRaised(short level,short code,String message,Throwable cause){
        if(level==AlertLevel.fatal&&alert.length()==0){
            alert="local "+code;
            if(cause!=null){
                String name=cause.getClass().getName();
                alert+=" "+name.substring(name.lastIndexOf('.')+1);
            }
        }
    }
    String diagnosis(){
        if(certificateIssue!=null)return certificateIssue+" "+fingerprint;
        return at()+" "+alert;
    }
    public void notifySelectedCipherSuite(int selected){
        super.notifySelectedCipherSuite(selected);mark("T14 "+selected);
    }
    private volatile String checkpoint="T01 client";
    private final StringBuffer path=new StringBuffer();
    public void mark(String name){
        checkpoint=name;
        // Reserve space for the log prefix. Retain the failure end of the trace
        // even if a peer repeats messages and the initial steps no longer fit.
        if(path.length()+name.length()+3>940){
            String previous=path.toString();
            int cut=previous.indexOf(" > ",previous.length()/3);
            path.setLength(0);
            path.append("...");
            if(cut>=0)path.append(previous.substring(cut));
        }
        if(path.length()>0)path.append(" > ");
        path.append(name);
    }
    String at(){return checkpoint;}
    String trace(){return path.toString();}
    private static boolean loaded;
    // Only cache the successful local warm-up. The peer still verifies the
    // real server's certificate, dates and host-specific pin on every connection.
    private static synchronized void loadOnce(ApiTLS peer)throws IOException{
        if(!loaded){peer.prepare();loaded=true;}
    }

    // Load the same parsers and standard TLS parameters on a shallow stack.
    // The real server certificate is checked independently on every connection.
    void prepare()throws IOException{
        checkCertificate();
        verifyGroup(NamedCurve.secp256r1);
    }
    void checkCertificate()throws IOException{
        mark("T02 BBTlsUtils");
        BBTlsUtils.getDefaultSupportedSignatureAlgorithms();
        mark("T03 sample.der");
        InputStream in=getClass().getResourceAsStream("/sample.der");
        if(in==null)throw new IOException("local sample.der");
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try{
            byte[] buf=new byte[512];int n;
            while((n=in.read(buf))>0)data.write(buf,0,n);
        }finally{in.close();}
        mark("T04 X509");
        bb88cc0cd7.bc.asn1.x509.Certificate cert=bb88cc0cd7.bc.asn1.x509.Certificate.getInstance(data.toByteArray());
        mark("T05 DER");
        if(!matches(SAMPLE_PIN,cert.getEncoded("DER")))throw new IOException("local certificate");
        mark("T06 PublicKeyFactory");
        bb88cc0cd7.bc.crypto.util.PublicKeyFactory.createKey(cert.getSubjectPublicKeyInfo());
    }
    void verifyGroup(int group)throws IOException{
        mark(group==NamedCurve.secp256r1?"E00 P256":"E00 P384");
        String name=TlsECCUtils.getNameOfNamedCurve(group);
        mark("E01 provider");
        ECDomainParameters standard=BiliTlsCurves.load(name,this);
        if(standard==null)throw new IOException("missing profile");
        mark("E09 TLS lookup");
        ECDomainParameters bound=TlsECCUtils.getParametersForNamedCurve(group);
        if(bound==null || !standard.equals(bound))throw new IOException("profile mismatch");
        mark(bound.getCurve().getClass().getName().indexOf("SecP")>=0?"SEC named":"SEC generic");
        mark(group==NamedCurve.secp256r1?"P256 OK":"P384 OK");
    }
    public ProtocolVersion getMinimumVersion(){return ProtocolVersion.TLSv12;}
    public int[] getCipherSuites(){
        if(Pins.valid(host))return new int[]{
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
            CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,
            CipherSuite.TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384};
        return new int[] {CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,
                          CipherSuite.TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384};
    }
    public Hashtable getClientExtensions() throws IOException {
        mark("T11 extensions");
        Hashtable extensions=TlsExtensionsUtils.ensureExtensionsInitialised(super.getClientExtensions());
        mark("T12 SNI");
        Vector names=new Vector();
        names.addElement(new ServerName(NameType.host_name, host));
        TlsExtensionsUtils.addServerNameExtension(extensions,new ServerNameList(names));
        return extensions;
    }
    public TlsAuthentication getAuthentication(){return this;}
    public TlsCredentials getClientCredentials(CertificateRequest request){return null;}
    public void notifyServerCertificate(Certificate chain) throws IOException {
        mark("C01 chain");
        certificateIssue="CERT";
        if(chain==null || chain.isEmpty())throw new IOException("CERT");
        bb88cc0cd7.bc.asn1.x509.Certificate leaf=chain.getCertificateAt(0);
        mark("C02 dates");
        byte[] der=leaf.getEncoded("DER");
        fingerprint=new String(Hex.encode(hash(der)),"UTF-8").substring(0,10);
        long now=System.currentTimeMillis();
        certificateIssue="CERT DATE";
        String problem=dateIssue(leaf,now);
        if(problem!=null){certificateIssue=problem;throw new IOException(problem);}
        mark("C03 pin");
        certificateIssue="CERT PIN";
        if(!Pins.leaf(host,der)){
            bb88cc0cd7.bc.asn1.x509.Certificate ca=Pins.bundled(host,leaf);
            if(ca==null&&chain.getLength()>1)ca=chain.getCertificateAt(1);
            if(ca==null)throw new IOException(certificateIssue);
            certificateIssue="CERT SIGN";
            if(!Pins.signed(host,leaf,ca,now))throw new IOException(certificateIssue);
        }
        certificateIssue=null;
        mark("C04 verified");
    }
    static String dateIssue(bb88cc0cd7.bc.asn1.x509.Certificate leaf,long now)throws IOException{
        if(now<leaf.getStartDate().getDate().getTime())return "CERT DATE / EARLY";
        if(now>leaf.getEndDate().getDate().getTime())return "CERT DATE / LATE";
        return null;
    }
    static boolean matches(String pin,byte[] leaf){
        return Arrays.constantTimeAreEqual(Hex.decode(pin),hash(leaf));
    }
    private static byte[] hash(byte[] leaf){
        SHA256Digest hash=new SHA256Digest();
        hash.update(leaf,0,leaf.length);
        byte[] digest=new byte[hash.getDigestSize()];
        hash.doFinal(digest,0);
        return digest;
    }
    static SecureRandom entropy() {
        SecureRandom random=SecureRandom.getInstance("SHA256PRNG");
        random.setSeed(new ThreadedSeedGenerator().generateSeed(32,false));
        return random;
    }
    BBClient openProtocol(InputStream in,OutputStream out,SecureRandom random){
        mark("T08.0 base");
        BBBase.bbLoadBase(this);
        BBClient.bbLoadClient(this);
        return new BBClient(in,out,random,this);
    }
    BBClient connect(InputStream in, OutputStream out,SecureRandom random) throws IOException {
        loadOnce(this);
        BBClient session=openProtocol(in,out,random);
        mark("T09 connect");
        session.connect(this);
        mark("T20 ready");
        return session;
    }
}

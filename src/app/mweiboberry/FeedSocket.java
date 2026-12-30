package app.mweiboberry;

import java.io.*;
import javax.microedition.io.Connector;
import javax.microedition.io.StreamConnection;
import bb88cc0cd7.bc.crypto.tls.BBClient;
import bb88cc0cd7.me.security.SecureRandom;

final class FeedSocket implements Runnable {
    final String host;
    private long deadline;
    volatile boolean done,timeout;
    private StreamConnection socket;
    private InputStream input;
    private OutputStream output;
    ApiTLS peer;
    private BBClient client;
    private static SecureRandom generator;
    private static synchronized SecureRandom source(){
        if(generator==null)generator=ApiTLS.entropy();
        return generator;
    }
    static void randomBytes(byte[] bytes){source().nextBytes(bytes);}
    FeedSocket(){
        this(ApiTLS.UPDATES);}
    FeedSocket(String target){host=target;
        deadline=System.currentTimeMillis()+40000L;
    }
    void start(){new Thread(this).start();}
    synchronized void cancel(){
        done=true;notifyAll();
    }
    public void run(){
        synchronized(this){
            while(!done){
                long left=deadline-System.currentTimeMillis();
                if(left<=0){timeout=true;done=true;break;}
                try{wait(left);}catch(InterruptedException ex){done=true;}
            }
            notifyAll();
        }
        close();
    }
    private void close(){
        StreamConnection s;InputStream in;OutputStream out;
        synchronized(this){s=socket;in=input;out=output;socket=null;input=null;output=null;}
        try{if(s!=null)s.close();}catch(Throwable ignored){}
        try{if(in!=null)in.close();}catch(Throwable ignored){}
        try{if(out!=null)out.close();}catch(Throwable ignored){}
    }
    void drop(){client=null;close();}
    private void check()throws IOException{if(done)throw new IOException("stopped");}
    private void open()throws IOException{
        SecureRandom random=source();check();
        peer=new ApiTLS(host);
        StreamConnection s=dial();
        synchronized(this){if(!done)socket=s;}
        if(done){s.close();check();}
        InputStream in=s.openInputStream();
        synchronized(this){if(!done)input=in;}
        if(done){in.close();check();}
        OutputStream out=s.openOutputStream();
        synchronized(this){if(!done)output=out;}
        if(done){out.close();check();}
        client=peer.connect(in,out,random);
    }
    StreamConnection dial()throws IOException{
        return (StreamConnection)Connector.open("socket://"+host+":443;deviceside=true;interface=wifi",Connector.READ_WRITE,true);
    }

    byte[] updateFile(Ota update,int index)throws IOException{
        return updateRequest(Ota.ROOT+(update==null?"latest.txt":update.path(index)),
            update==null?4096:update.size[index]);
    }
    byte[] publicNotes(Ota update)throws IOException{
        if(!ApiTLS.UPDATES.equals(host))throw new IOException("route");
        // This is the last request on a version check. Do not let optional text
        // hold up the update or a second card for the whole socket timeout.
        synchronized(this){
            deadline=Math.min(deadline,System.currentTimeMillis()+3000L);
            notifyAll();
        }
        return updateRequest(Ota.ROOT+update.notePath(),192);
    }
    private byte[] updateRequest(String path,int limit)throws IOException{
        check();
        if(client==null)open();
        String request="GET "+path+" HTTP/1.1\r\nHost: "+host+"\r\nUser-Agent: WeiboBerry/"+Starter.VERSION+
            "\r\nAccept-Encoding: identity\r\nConnection: keep-alive\r\n\r\n";
        OutputStream out=client.getOutputStream();
        out.write(request.getBytes("UTF-8"));out.flush();
        Reply response=new Reply(client.getInputStream(),limit);
        byte[] bytes=response.body();
        if(!response.reusable())drop();
        check();return bytes;
    }
    synchronized void lifetime(int seconds){
        deadline=System.currentTimeMillis()+seconds*1000L;
        notifyAll();
    }
    Reply send(String request,int cap)throws IOException{
        check();if(client==null)open();
        OutputStream out=client.getOutputStream();
        out.write(request.getBytes("UTF-8"));out.flush();
        return new Reply(client.getInputStream(),cap);
    }
}

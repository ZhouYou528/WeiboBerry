package app.mweiboberry;
import java.net.*;
import java.io.*;
import bb88cc0cd7.bc.crypto.tls.BBClient;

// Test process only. Trust a disposable localhost fixture for this JVM only.
public class Loopback {
    public static void main(String[] args) throws Exception {
        ApiTLS peer=new ApiTLS(Web.VISITOR);
        if(!args[1].equals("-"))Defaults.LEAF[0]=args[1];
        try(Socket s=new Socket("127.0.0.1",Integer.parseInt(args[0]))){
            s.setSoTimeout(6500);
            BBClient c=peer.connect(s.getInputStream(),s.getOutputStream(),ApiTLS.entropy());
            c.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".getBytes("US-ASCII"));
            c.getOutputStream().flush();
            if(!new String(new Reply(c.getInputStream(),200).body(),"US-ASCII").equals("ok"))throw new IOException("body");
            System.out.println("PASS "+peer.at());
        }catch(Exception e){
            System.out.println(e+" "+peer.diagnosis());System.exit(1);
        }
    }
}

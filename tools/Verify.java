package app.mweiboberry;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import bb88cc0cd7.bc.crypto.tls.BBClient;

/** Compile against a preserved client JAR on the desktop only. */
public final class Verify {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("verification failed");
    }
    private static void local(String prior, Path root) throws Exception {
        byte[] raw = Files.readAllBytes(root.resolve("latest.txt"));
        Ota plan = new Ota(raw);
        check(plan.newer(prior) && !plan.newer(plan.version));
        check(Ota.ROOT.equals("/ZhouYou528/WeiboBerry/ota/"));
        Path note = root.resolve(plan.notePath());
        if (Files.exists(note)) {
            plan.attachNotes(Files.readAllBytes(note));
            System.out.println(plan.notes);
        }
        for (int i=0; i<plan.size.length; i++) {
            byte[] data = Files.readAllBytes(root.resolve(plan.path(i)));
            plan.check(i,data);
            data[0] ^= 1;
            try { plan.check(i,data); throw new AssertionError("corrupt file accepted"); }
            catch (IOException expected) {}
        }
        System.out.println("PASS old reader "+prior+" -> "+plan.version+" / "+plan.size.length+" files");
    }
    private static void network(boolean live, String version) throws Exception {
        String host = ApiTLS.UPDATES;
        ApiTLS peer = new ApiTLS(host);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host,443),10000);
            s.setSoTimeout(15000);
            BBClient c=peer.connect(s.getInputStream(),s.getOutputStream(),ApiTLS.entropy());
            System.out.println("PASS "+host+" "+peer.at());
            if(!live)return;
            Ota plan=null;
            for(int i=-1;plan==null||i<plan.size.length;i++){
                String path=Ota.ROOT+(i<0?"latest.txt":plan.path(i));
                String req="GET "+path+" HTTP/1.1\r\nHost: "+host+"\r\nUser-Agent: WeiboBerry/"+version+
                    "\r\nAccept-Encoding: identity\r\nConnection: keep-alive\r\n\r\n";
                c.getOutputStream().write(req.getBytes("UTF-8"));
                c.getOutputStream().flush();
                Reply reply=new Reply(c.getInputStream(),i<0?4096:plan.size[i]);
                byte[] data=reply.body();
                if(i<0){plan=new Ota(data);check(plan.version.equals(version));}
                else plan.check(i,data);
                System.out.println("PASS "+path);
                if(i+1<plan.size.length&&!reply.reusable())throw new IOException("connection ended, verify files separately");
            }
        } catch(Exception e) {
            System.err.println("Stage "+peer.at());
            throw e;
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length==1&&args[0].equals("--tls"))network(false,"");
        else if(args.length==2&&args[0].equals("--live"))network(true,args[1]);
        else if(args.length==2)local(args[0], Paths.get(args[1]));
        else throw new IllegalArgumentException("OLD_VERSION OTA_DIR | --tls | --live VERSION");
    }
}

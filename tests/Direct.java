package app.mweiboberry;
import java.net.*;
public class Direct {
    public static void main(String[] args) throws Exception {
        int failures=0;
        for(String host:Defaults.HOST){
            ApiTLS peer=new ApiTLS(host);
            try(Socket s=new Socket()){
                s.connect(new InetSocketAddress(host,443),5500);
                s.setSoTimeout(12000);
                peer.connect(s.getInputStream(),s.getOutputStream(),ApiTLS.entropy());
                System.out.println("PASS "+host+" "+peer.at());
            }catch(Exception e){
                System.out.println("FAIL "+host+" "+peer.at()+" "+e); failures++;
            }
        }
        if(failures>0)System.exit(1);
    }
}

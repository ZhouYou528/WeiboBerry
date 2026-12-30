package app.mweiboberry;
import java.io.*;
public class WireCheck {
    static void ok(boolean v){if(!v)throw new AssertionError();}
    static Reply reply(String wire)throws Exception{
        return new Reply(new ByteArrayInputStream(wire.getBytes("UTF-8")),64);
    }
    public static void main(String[] args)throws Exception{
        ok(!Pins.valid("raw.githubusercontent.com"));
        Reply r=reply("HTTP/1.1 200 OK\r\nSet-Cookie: SVB=skip\r\nSet-Cookie: SUB=Test; Path=/\r\nSet-Cookie: SUBP=Abc; Secure\r\nTransfer-Encoding: chunked\r\n\r\n2\r\n{}\r\n0\r\n\r\n");
        ok(new String(r.body(),"UTF-8").equals("{}"));ok(r.cookies.equals("SUB=Test; SUBP=Abc"));
        for(String s:new String[]{"302 Found\r\nLocation: https://example.org","200 OK\r\nContent-Length: 9000","200 OK\r\nContent-Length: 3"}){
            try{reply("HTTP/1.1 "+s+"\r\n\r\n").body();throw new AssertionError();}catch(IOException expected){}
        }
        for(int len:new int[]{0,2,4096,87123}){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            out.write(("HTTP/1.1 200 OK\r\nContent-Length: "+len+"\r\n\r\n").getBytes("UTF-8"));
            byte[] data=new byte[len];new java.util.Random(17).nextBytes(data);out.write(data);
            Reply fixed=new Reply(new ByteArrayInputStream(out.toByteArray()),len);
            ok(java.util.Arrays.equals(fixed.body(),data)&&fixed.reusable());
        }
        new ApiTLS(ApiTLS.UPDATES).prepare();
        System.out.println("PASS TLS warmup, framing, visitor cookies, host policy");
    }
}

package app.mweiboberry;
import java.io.*;
import java.nio.file.*;
import bb88cc0cd7.bc.asn1.x509.Certificate;
public class TrustTest {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    static byte[] bytes(String name)throws Exception{return Files.readAllBytes(Paths.get("tests/trust/"+name));}
    public static void main(String[] args)throws Exception{
        byte[] raw=bytes("791af9ca.der");
        Certificate leaf=Certificate.getInstance(raw);
        Certificate ca=Certificate.getInstance(java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bytes("geoCN.ca"))).getEncoded());
        long now=java.time.Instant.parse("2026-12-28T00:00:00Z").toEpochMilli();
        for(int i=0;i<6;i++){
            String host=Defaults.HOST[i];
            check(Pins.leaf(host,raw));check(Pins.signed(host,leaf,ca,now));
        }
        check(!Pins.signed(Web.MOBILE,leaf,leaf,now));
        check(!Pins.signed(Web.MOBILE,leaf,ca,now+864000000L));
        check(!Pins.signed(Web.VISITOR,Certificate.getInstance(bytes("703ed8f4.der")),ca,now));
        check(!Pins.signed(Web.MOBILE,Certificate.getInstance(bytes("963313f9.der")),ca,now));
        check(!Pins.leaf(Web.MOBILE,bytes("963313f9.der")));
        check(Pins.leaf(ApiTLS.UPDATES,bytes("8be57550.der")));
        check(!Pins.leaf(Web.MOBILE,bytes("8be57550.der")));
        check(!Pins.leaf(ApiTLS.UPDATES,raw));
        check(!Pins.valid("wx1.sinaimg.cn.example"));
        Certificate visitor=Certificate.getInstance(bytes("fa06e195.der"));
        check(Pins.bundled(Web.VISITOR,visitor).equals(ca));
        check(!Pins.signed(Web.VISITOR,visitor,ca,now));
        check(Pins.leaf(Web.VISITOR,bytes("0f1c91e8.der")));
        check(!Pins.leaf(Web.VISITOR,bytes("46ee7d56.der")));
        check(Pins.signed(Web.MOBILE,Certificate.getInstance(bytes("46ee7d56.der")),ca,now));
        check(Pins.bundled(Web.VISITOR,Certificate.getInstance(bytes("f8876bea.der")))!=null);
        raw[raw.length-1]^=1;
        check(!Pins.leaf(Web.MOBILE,raw));
        check(!Pins.signed(Web.MOBILE,Certificate.getInstance(raw),ca,now));
        System.out.println("PASS exact pins, issuer signature, DNS scope, expiry, CT rejection, altered leaf");
    }
}

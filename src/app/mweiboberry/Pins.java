package app.mweiboberry;

import java.io.IOException;
import bb88cc0cd7.bc.asn1.*;
import bb88cc0cd7.bc.asn1.x509.*;
import bb88cc0cd7.bc.crypto.signers.RSADigestSigner;
import bb88cc0cd7.bc.crypto.digests.SHA256Digest;
import bb88cc0cd7.bc.crypto.util.PublicKeyFactory;
import bb88cc0cd7.bc.util.Arrays;

/** Closed set of reviewed issuances. No device settings or network-learned trust. */
final class Pins {
    static int route(String host){
        for(int i=0;i<Defaults.HOST.length;i++)if(Defaults.HOST[i].equals(host))return i;
        return -1;
    }
    static boolean valid(String host){return route(host)>=0&&!ApiTLS.UPDATES.equals(host);}
    static boolean leaf(String host,byte[] der){
        int r=route(host);if(r<0)return false;
        for(int i=0;i<Defaults.LEAF.length;i++)
            if(Defaults.ROUTE[i].indexOf("0123456789abcdef".charAt(r))>=0 && Defaults.LEAF[i].length()>0 &&
               ApiTLS.matches(Defaults.LEAF[i],der))return true;
        return false;
    }
    // Some CDN nodes send an incomplete chain. Only use the reviewed
    // issuer for this host and serial. signed() rechecks its full DER pin.
    static Certificate bundled(String host,Certificate cert)throws IOException{
        int r=route(host);
        if(r<0||!valid(host))return null;
        String serial=cert.getSerialNumber().getValue().toString(16);
        for(int i=0;i<Defaults.SERIAL.length;i++){
            if(Defaults.ROUTE[i].indexOf("0123456789abcdef".charAt(r))<0||!Defaults.SERIAL[i].equals(serial))continue;
            String name="/issuer-"+Defaults.ISSUER[i].substring(0,12)+".der";
            java.io.InputStream in=new Pins().getClass().getResourceAsStream(name);
            if(in==null)return null;
            try{
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                byte[] chunk=new byte[512];int n;
                while((n=in.read(chunk))>0)out.write(chunk,0,n);
                return Certificate.getInstance(out.toByteArray());
            }finally{in.close();}
        }
        return null;
    }
    // CT can publish the precertificate only. Bind the final leaf to the exact
    // issuer certificate, reviewed serial and DNS name, then verify its signature.
    static boolean signed(String host,Certificate cert,Certificate issuer,long now)throws IOException{
        int r=route(host);
        if(r<0||ApiTLS.UPDATES.equals(host)||issuer==null||
           ApiTLS.dateIssue(issuer,now)!=null||ApiTLS.dateIssue(cert,now)!=null)return false;
        String serial=cert.getSerialNumber().getValue().toString(16);
        boolean found=false;
        for(int i=0;i<Defaults.SERIAL.length;i++){
            if(Defaults.ROUTE[i].indexOf("0123456789abcdef".charAt(r))>=0 && Defaults.SERIAL[i].equals(serial)
                && ApiTLS.matches(Defaults.ISSUER[i],issuer.getEncoded("DER"))){found=true;break;}
        }
        if(!found||!Arrays.areEqual(cert.getIssuer().getEncoded("DER"),issuer.getSubject().getEncoded("DER")))return false;
        TBSCertificate t=cert.getTBSCertificate();
        if(!cert.getSignatureAlgorithm().equals(t.getSignature())||
           !"1.2.840.113549.1.1.11".equals(t.getSignature().getAlgorithm().getId()))return false;
        Extensions ex=t.getExtensions();
        if(ex==null||ex.getExtension(new ASN1ObjectIdentifier("1.3.6.1.4.1.11129.2.4.3"))!=null)return false;
        ASN1ObjectIdentifier[] critical=ex.getCriticalExtensionOIDs();
        for(int i=0;i<critical.length;i++)
            if(!critical[i].equals(Extension.keyUsage)&&!critical[i].equals(Extension.basicConstraints))return false;
        BasicConstraints bc=BasicConstraints.fromExtensions(ex);
        KeyUsage ku=KeyUsage.fromExtensions(ex);
        ExtendedKeyUsage eku=ExtendedKeyUsage.fromExtensions(ex);
        if(bc==null||bc.isCA()||ku==null||!ku.hasUsages(KeyUsage.digitalSignature)
           ||eku==null||!eku.hasKeyPurposeId(KeyPurposeId.id_kp_serverAuth))return false;
        GeneralNames san=GeneralNames.fromExtensions(ex,Extension.subjectAlternativeName);
        if(san==null)return false;
        GeneralName[] names=san.getNames();
        String wildcard="*"+host.substring(host.indexOf('.'));
        boolean match=false;
        for(int i=0;i<names.length;i++){
            if(names[i].getTagNo()!=GeneralName.dNSName)continue;
            String dns=DERIA5String.getInstance(names[i].getName()).getString();
            if(host.equalsIgnoreCase(dns)||wildcard.equalsIgnoreCase(dns)){match=true;break;}
        }
        if(!match)return false;
        RSADigestSigner verifier=new RSADigestSigner(new SHA256Digest());
        verifier.init(false,PublicKeyFactory.createKey(issuer.getSubjectPublicKeyInfo()));
        byte[] bytes=t.getEncoded("DER");
        verifier.update(bytes,0,bytes.length);
        return verifier.verifySignature(cert.getSignature().getBytes());
    }
}

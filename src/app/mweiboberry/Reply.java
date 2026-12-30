package app.mweiboberry;
import java.io.*;

final class Reply extends InputStream {
    private final InputStream in;
    private final int limit;
    private final byte[] buf=new byte[4096];
    private int pos, count, headerBytes;
    private boolean persistent,chunks,finished;
    private int remaining,total;
    int received(){return total;}
    boolean reusable(){return finished && persistent && pos==count;}
    Reply(InputStream in){this(in,256*1024);}
    Reply(InputStream in,int cap){this.in=in;limit=cap;}
    private int next() throws IOException{
        if(pos>=count){
            count=in.read(buf,0,buf.length);pos=0;
            if(count<=0)throw new IOException("HTTP short read");
        }
        return buf[pos++] & 255;
    }
    private String line()throws IOException{
        StringBuffer text=new StringBuffer();
        while(++headerBytes<=32768){
            int b=next();
            if(b==13){
                if(next()!=10)throw new IOException("HTTP header");
                return text.toString();
            }
            if(b==10 || text.length()>=4096)throw new IOException("HTTP header");
            text.append((char)b);
        }
        throw new IOException("HTTP header limit");
    }
    private int size(String value,int radix)throws IOException{
        int n;
        try {n=Integer.parseInt(value.trim(),radix);}
        catch(NumberFormatException e){throw new IOException("HTTP length");}
        if(n<0 || n>limit)throw new IOException("HTTP size limit");
        return n;
    }
    String cookies="",type="";
    void openBody()throws IOException{
        String s=line();
        if(s.length()<12 || !(s.startsWith("HTTP/1.1 ") || s.startsWith("HTTP/1.0 ")) || (s.length()>12 && s.charAt(12)!=32))throw new IOException("HTTP status");
        for(int i=9;i<12;i++)if(s.charAt(i)<'0'||s.charAt(i)>'9')throw new IOException("HTTP status");
        String status=s.substring(9,12);

        if(!"200".equals(status))throw new IOException("HTTP "+status);
        persistent=s.startsWith("HTTP/1.1 ");
        int length=-1;
        while((s=line()).length()>0){
            int i=s.indexOf(':');
            if(i<1)throw new IOException("HTTP header");
            String k=s.substring(0,i).trim().toLowerCase();
            String v=s.substring(i+1).trim().toLowerCase();
            if(k.equals("set-cookie"))cookies=Web.addCookie(cookies,s.substring(i+1).trim());
            if(k.equals("content-type"))type=v;
            if(k.equals("connection")){
                if(!"keep-alive".equals(v))persistent=false;
            }else if(k.equals("transfer-encoding")){
                if(!"chunked".equals(v) || chunks)throw new IOException("HTTP transfer");
                chunks=true;
            }else if(k.equals("content-length")){
                if(length!=-1)throw new IOException("HTTP length");
                length=size(v,10);
            }else if(k.equals("content-encoding") && !"identity".equals(v))
                throw new IOException("HTTP compression");
        }

        if(chunks==(length>=0))throw new IOException("HTTP framing");
        if(!chunks)remaining=length;
    }
    private boolean more()throws IOException{
        if(remaining>0)return true;
        if(finished)return false;
        if(chunks){
            if(total>0 && (next()!=13 || next()!=10))throw new IOException("HTTP chunk");
            String line=line();
            int semi=line.indexOf(';');
            remaining=size(semi<0?line:line.substring(0,semi),16);
            if(remaining>limit-total)throw new IOException("HTTP size limit");
            if(remaining>0)return true;
            while(line().length()>0){}
        }
        finished=true;return false;
    }
    public int read()throws IOException{
        if(!more())return -1;
        int b=next();remaining--;total++;return b;
    }
    public int read(byte[] dst,int off,int len)throws IOException{
        if(off<0 || len<0 || len>dst.length-off)throw new IndexOutOfBoundsException();
        if(len==0)return 0;
        if(!more())return -1;
        if(pos>=count){next();pos--;}
        int n=Math.min(len,Math.min(remaining,count-pos));
        System.arraycopy(buf,pos,dst,off,n);
        pos+=n;remaining-=n;total+=n;return n;
    }
    byte[] body()throws IOException{
        openBody();
        // A framed response needs just one allocation, including large JSON feeds.
        if(!chunks){
            byte[] raw=new byte[remaining];
            int off=0;
            while(more())off+=read(raw,off,raw.length-off);
            return raw;
        }
        ByteArrayOutputStream dst=new ByteArrayOutputStream(8192);
        while(more()){
            if(pos>=count){next();pos--;}
            int n=Math.min(remaining,count-pos);
            dst.write(buf,pos,n);
            pos+=n;remaining-=n;total+=n;
        }
        return dst.toByteArray();
    }
}

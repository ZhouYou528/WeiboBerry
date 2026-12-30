package app.mweiboberry;

import java.io.*;
import java.util.Vector;


final class Web {
    static final String VISITOR="visitor.passport.weibo.cn", MOBILE="m.weibo.cn";
    private static final String FORM="cb=visitor_gray_callback&tid=&from=weibo";
    private static volatile String guest="";
    private volatile FeedSocket socket;
    private volatile boolean cancelled;
    boolean restricted;
    String failure="";
    volatile String stage="准备连接";
    // One API slot and one media slot. Check out only an exact host match.
    private static final FeedSocket[] idle=new FeedSocket[2];
    private static synchronized FeedSocket take(String host,int seconds){
        int index=host.equals(MOBILE)?0:1;
        FeedSocket s=idle[index];
        if(s==null||!host.equals(s.host))return null;
        idle[index]=null;
        if(s.done)return null;
        s.lifetime(seconds);return s;
    }
    private static synchronized void park(FeedSocket s){
        int index=s.host.equals(MOBILE)?0:1;
        if(idle[index]!=null)idle[index].cancel();
        s.lifetime(10);idle[index]=s;
    }
    static synchronized void shutdown(){
        for(int i=0;i<idle.length;i++){
            if(idle[i]!=null)idle[i].cancel();
            idle[i]=null;
        }
    }
    static String addCookie(String old,String raw){
        if(raw==null)return old;
        int end=raw.indexOf(';');if(end>=0)raw=raw.substring(0,end);
        if(!(raw.startsWith("SUB=")||raw.startsWith("SUBP="))||raw.length()>2500)return old;
        for(int i=0;i<raw.length();i++)if(raw.charAt(i)<33||raw.charAt(i)>126)return old;
        return old.length()==0?raw:old+"; "+raw;
    }
    synchronized void stop(){
        cancelled=true;
        if(socket!=null)socket.cancel();
    }
    void check()throws IOException{if(cancelled)throw new IOException("已取消或连接超时");}
    private byte[] request(String host,String path,int limit)throws IOException{
        check();
        boolean post=host.equals(VISITOR), api=host.equals(MOBILE);
        boolean detail=api&&path.startsWith("/detail/");
        String cookie=api?guest:"";
        String type="",set="";byte[] bytes;
        if(!Pins.valid(host))throw new IOException("不支持该主机");
        stage=post?"建立访客会话":api?"连接微博":"下载图片";
        int seconds=!api&&!post&&limit<=96*1024?16:40;
        FeedSocket s=post?null:take(host,seconds);
        boolean reused=s!=null;
        while(true){
            boolean kept=false;
            if(s==null){s=new FeedSocket(host);s.lifetime(seconds);s.start();}
            socket=s;
            try{
                check();
                String req=(post?"POST ":"GET ")+path+" HTTP/1.1\r\nHost: "+host+
                    "\r\nUser-Agent: WeiboBerry/"+Starter.VERSION+"\r\nAccept-Encoding: identity\r\nConnection: "+(post?"close":"keep-alive")+"\r\n"+
                    (api?"Cookie: "+cookie+"\r\n":"")+
                    (post?"Content-Type: application/x-www-form-urlencoded\r\nContent-Length: "+FORM.length()+"\r\n\r\n"+FORM:"\r\n");
                Reply reply=s.send(req,limit);
                if(api)stage="接收微博";
                bytes=reply.body();type=reply.type;set=reply.cookies;
                check();
                if(!post&&reply.reusable()&&type!=null&&(api?type.indexOf("json")>=0:type.startsWith("image/"))){
                    socket=null;park(s);kept=true;
                }
                break;
            }catch(IOException error){
                String reason=error.getMessage();
                if(reused&&!cancelled&&!s.timeout&&!"HTTP 403".equals(reason)&&
                    (reason==null||reason.equals("HTTP short read")||!reason.startsWith("HTTP "))){
                    s.cancel();socket=null;s=null;reused=false;continue;
                }
                if(s.timeout)reason="连接超时";
                else if(s.peer!=null&&(s.peer.certificateIssue!=null||reason==null||reason.startsWith("Internal TLS")||!s.peer.at().equals("T20 ready"))){
                    reason=s.peer.diagnosis();
                }else if(reason==null||!reason.startsWith("HTTP "))reason="连接中断";
                if(api&&("HTTP 302".equals(reason)||"HTTP 301".equals(reason)||"HTTP 403".equals(reason)||"HTTP 401".equals(reason)))restricted=true;
                failure=(post?"访客":api?"微博":host)+"  "+reason;
                throw error;
            }finally{if(!kept&&s!=null)s.cancel();socket=null;}
        }
        check();
        if(post){
            if(set.indexOf("SUB=")<0)throw new IOException("访客会话不可用");
            guest=set;
        }else if(api&&!detail&&(type==null||type.toLowerCase().indexOf("json")<0)){restricted=true;throw new IOException("微博要求验证，已停止");}
        return bytes;
    }
    String full(String id)throws Exception{
        if(!Note.digits(id))throw new IOException("无效编号");
        if(guest.length()==0)request(VISITOR,"/visitor/genvisitor2",16384);
        return Note.expanded(request(MOBILE,"/detail/"+id,384*1024),id);
    }
    Vector load(int mode,String value)throws Exception{return load(mode,value,1);}
    Vector load(int mode,String value,int page)throws Exception{return load(mode,value,page,"");}
    Vector load(int mode,String value,int page,String cursor)throws Exception{
        if(guest.length()==0)request(VISITOR,"/visitor/genvisitor2",16384);
        String path="/api/container/getIndex?containerid=";
        String next=page>1&&Note.digits(cursor)&&!"0".equals(cursor)?"&since_id="+cursor:"&page="+page;
        if(mode==Note.TRENDS)path+="106003type%3D25%26t%3D3%26disable_hot%3D1%26filter_type%3Drealtimehot";
        else if(mode==Note.POPULAR)path+="102803"+next;
        else if(mode==Note.TOPIC)path+="100103type%3D1%26q%3D"+Note.encode(value)+"&page="+page;
        else if(mode==Note.SEARCH)path+="100103type%3D3%26q%3D"+Note.encode(value)+"&page=1";
        else{
            if(!Note.digits(value))throw new IOException("无效编号");
            if(mode==Note.PROFILE)path+="100505"+value;
            else if(mode==Note.HOT)path="/api/comments/hotflow?id="+value+"&mid="+value+"&max_id_type=0";
            else if(mode==Note.COMMENTS)path="/api/comments/show?id="+value+"&page="+page;
            else path+="230413"+value+next+"&count=20";
        }
        try{
            byte[] raw=request(MOBILE,path,384*1024);
            stage="整理内容";return Note.parse(raw,mode);
        }
        catch(IOException e){guest="";throw e;}
    }
    byte[] photo(String url)throws IOException{return photo(url,480*1024);}
    byte[] photo(String url,int cap)throws IOException{
        int i=url.indexOf('/',8);
        if(!url.startsWith("https://")||i<9)throw new IOException("图片地址无效");
        String host=url.substring(8,i);
        if(!host.endsWith(".sinaimg.cn"))throw new IOException("非微博图床");
        for(int j=8;j<url.length();j++){
            char c=url.charAt(j);
            if(c<33||c>126||c==';'||c=='\\'||(j<i&&!(c>='a'&&c<='z'||c>='0'&&c<='9'||c=='.'||c=='-')))throw new IOException("图片地址无效");
        }
        return request(host,url.substring(i),cap);
    }
}

package app.mweiboberry;

import java.io.*;
import java.util.Vector;


final class Web {
    static final String VISITOR="visitor.passport.weibo.cn", MOBILE="m.weibo.cn";
    private static final String FORM="cb=visitor_gray_callback&tid=&from=weibo";
    private static volatile String guest="";
    private volatile FeedSocket socket;
    private volatile boolean cancelled;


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
        String cookie=api?guest:"";
        String type="",set="";byte[] bytes;
        if(!Pins.valid(host))throw new IOException("不支持该主机");
        {
            FeedSocket s=new FeedSocket(host);socket=s;s.start();
            try{
                check();
                String req=(post?"POST ":"GET ")+path+" HTTP/1.1\r\nHost: "+host+
                    "\r\nUser-Agent: WeiboBerry/"+Starter.VERSION+"\r\nAccept-Encoding: identity\r\nConnection: close\r\n"+
                    (api?"Cookie: "+cookie+"\r\n":"")+
                    (post?"Content-Type: application/x-www-form-urlencoded\r\nContent-Length: "+FORM.length()+"\r\n\r\n"+FORM:"\r\n");
                Reply reply=s.send(req,limit);bytes=reply.body();type=reply.type;set=reply.cookies;
            }finally{s.cancel();socket=null;}
        }
        check();
        if(post){
            if(set.indexOf("SUB=")<0)throw new IOException("访客会话不可用");
            guest=set;
        }else if(api&&(type==null||type.toLowerCase().indexOf("json")<0))throw new IOException("微博要求验证，已停止");
        return bytes;
    }
    Vector load(int mode,String value)throws Exception{
        if(guest.length()==0)request(VISITOR,"/visitor/genvisitor2",16384);
        String path="/api/container/getIndex?containerid=";
        if(mode==Note.SEARCH)path+="100103type%3D3%26q%3D"+Note.encode(value)+"&page=1";
        else{
            if(!Note.digits(value))throw new IOException("无效编号");
            if(mode==Note.PROFILE)path+="100505"+value;
            else if(mode==Note.COMMENTS)path="/api/comments/show?id="+value+"&page=1";
            else path+="230413"+value+"&page=1&count=20";
        }
        try{return Note.parse(request(MOBILE,path,384*1024),mode);}
        catch(IOException e){guest="";throw e;}
    }
    byte[] photo(String url)throws IOException{
        int i=url.indexOf('/',8);
        if(!url.startsWith("https://")||i<9)throw new IOException("图片地址无效");
        String host=url.substring(8,i);
        if(!host.endsWith(".sinaimg.cn"))throw new IOException("非微博图床");
        for(int j=8;j<url.length();j++){
            char c=url.charAt(j);
            if(c<33||c>126||c==';'||c=='\\'||(j<i&&!(c>='a'&&c<='z'||c>='0'&&c<='9'||c=='.'||c=='-')))throw new IOException("图片地址无效");
        }
        return request(host,url.substring(i),480*1024);
    }
}

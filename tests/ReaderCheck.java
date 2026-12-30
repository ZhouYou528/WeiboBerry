package app.mweiboberry;
import java.util.*;
import java.io.*;
import java.nio.file.*;

public class ReaderCheck {
    static void check(boolean hit){if(!hit)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        check(Note.plain("甲<br/>乙&amp;<img alt=\"[笑]\"/>").equals("甲\n乙&[笑]"));
        check(Note.encode("人").equals("%E4%BA%BA"));
        check(Note.parse("{\"ok\":1,\"data\":{\"cards\":[{},null]}}".getBytes("UTF-8"),Note.POSTS).isEmpty());
        try{Note.parse("{\"ok\":0}".getBytes("UTF-8"),Note.SEARCH);throw new AssertionError();}catch(IOException expected){}
        Vector v=new Vector();
        Note pics=new Note();pics.photo="https://wx2.sinaimg.cn/orj360/a.jpg\nhttps://wx2.sinaimg.cn/large/b.jpg\n";
        check(Note.square(pics.picture(0)).equals("https://wx2.sinaimg.cn/square/a.jpg"));
        check(pics.picture(1).endsWith("/b.jpg")&&pics.picture(2).equals(""));
        for(String id:new String[]{"8","12","10","8"}){
            Note n=new Note("10","测试");n.id=id;Note.insert(v,n);
        }
        check(v.size()==3&&((Note)v.firstElement()).id.equals("12"));
        check(Note.links("看 #风景# @甲乙 和 #风景#").size()==2);
        check(Note.newer("100","99")&&!Note.newer("8","9"));
        check(pics.photos()==2);
        byte[] html="<script>{\"status\":{\"id\":\"33\",\"text\":\"文本 } { <br/>正文\"}}</script>".getBytes("UTF-8");
        check(Note.expanded(html,"33").equals("文本 } { \n正文"));
        try{Note.expanded(html,"77");throw new AssertionError();}catch(IOException expected){}
        if(args.length>0&&Files.exists(Paths.get(args[0],"wb020.html"))){
            String text=Note.expanded(Files.readAllBytes(Paths.get(args[0],"wb020.html")),"5381483707764965");
            check(text.length()>150);System.out.println("Full body "+text.length());
            for(String f:new String[]{"topic020","page020","hot020"}){
                String json=new String(Files.readAllBytes(Paths.get(args[0],f+".json")),"UTF-8");
                boolean hot=f.startsWith("hot");
                if(!hot)json="{\"ok\":1,\"data\":"+json+"}";
                Vector items=Note.parse(json.getBytes("UTF-8"),hot?Note.HOT:f.startsWith("page")?Note.COMMENTS:Note.TOPIC);
                check(items.size()>0);
                if(hot)check(((Note)items.firstElement()).body.indexOf("\n    @")>0);
                if(f.startsWith("page"))check(Integer.parseInt(((Note)items.firstElement()).counts)>1);
                System.out.println(f+" "+items.size());
            }
        }
        Vector batch=new Vector();
        for(int i=0;i<70;i++){Note x=new Note();x.id=""+i;batch.addElement(x);}
        check(Note.append(new Vector(),batch).size()==60);
        check(Note.parse("{\"ok\":1,\"data\":{\"cards\":[]}}".getBytes("UTF-8"),Note.TRENDS).isEmpty());
        if(args.length>0&&Files.exists(Paths.get(args[0],"030trends.json"))){
            String[] files={"trends","hot","find","user1"};
            int[] modes={Note.TRENDS,Note.POPULAR,Note.TOPIC,Note.POSTS};
            for(int i=0;i<files.length;i++){
                Vector posts=Note.parse(Files.readAllBytes(Paths.get(args[0],"030"+files[i]+".json")),modes[i]);
                check(!posts.isEmpty());
                Note first=(Note)posts.firstElement();
                if(i==0)check(first.id.equals("1")&&posts.size()<=50);
                if(i==1||i==3)check(Note.digits(first.cursor));
                check(Note.append(posts,posts).size()==posts.size());
                System.out.println(files[i]+" "+posts.size());
            }
        }
        if(args.length>0){
            String[] names={"search","user","feed","comments"};
            for(int i=0;i<4;i++){
                v=Note.parse(Files.readAllBytes(Paths.get(args[0],names[i]+".json")),i+1);
                check(!v.isEmpty());Note n=(Note)v.firstElement();
                System.out.println(names[i]+" "+v.size()+" "+n.name);
                if(i==2)check(n.body.length()>0&&Note.digits(n.id));
                ByteArrayOutputStream b=new ByteArrayOutputStream();
                n.write(new DataOutputStream(b));
                Note copy=new Note(new DataInputStream(new ByteArrayInputStream(b.toByteArray())));
                check(n.body.equals(copy.body)&&n.id.equals(copy.id)&&n.photo.equals(copy.photo));
            }
        }
        System.out.println("PASS");
    }
}

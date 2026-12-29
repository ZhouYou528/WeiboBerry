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
        for(String id:new String[]{"8","12","10","8"}){
            Note n=new Note("10","测试");n.id=id;Note.insert(v,n);
        }
        check(v.size()==3&&((Note)v.firstElement()).id.equals("12"));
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

package app.mweiboberry;

import java.io.*;
import java.util.Vector;
import org.json.me.*;

final class Note {
    String id="", uid="", name="", body="", when="", stats="", photo="";
    Note(){}
    Note(String user,String label){uid=user;name=label;}
    static boolean digits(String s){
        if(s==null||s.length()==0||s.length()>22)return false;
        for(int i=0;i<s.length();i++)if(s.charAt(i)<'0'||s.charAt(i)>'9')return false;
        return true;
    }
    static String clip(String s,int max){return s.length()>max?s.substring(0,max-1)+"…":s;}
    static String plain(String s){
        StringBuffer out=new StringBuffer();
        for(int i=0;i<s.length()&&out.length()<3200;i++){
            char c=s.charAt(i);
            if(c=='<'){
                int end=s.indexOf('>',i);
                if(end>i){
                    String tag=s.substring(i+1,end);
                    if(tag.startsWith("br")||tag.equals("/p"))out.append('\n');
                    int a=tag.indexOf("alt=\"");
                    if(tag.startsWith("img")&&a>=0){
                        int b=tag.indexOf('"',a+5);
                        if(b>a)out.append(tag.substring(a+5,b));
                    }
                    i=end;continue;
                }
            }
            if(c=='&'){
                int end=s.indexOf(';',i);
                if(end>i&&end-i<10){
                    String ent=s.substring(i+1,end);
                    String[] keys={"amp","lt","gt","quot","nbsp","#39","apos"};
                    int n=0;
                    while(n<keys.length&&!keys[n].equals(ent))n++;
                    if(n<keys.length){out.append("&<>\" ''".charAt(n));i=end;continue;}
                }
            }
            out.append(c);
        }
        return out.toString().trim();
    }
    static String encode(String s)throws IOException{
        byte[] b=s.getBytes("UTF-8");
        StringBuffer out=new StringBuffer();String hex="0123456789ABCDEF";
        for(int i=0;i<b.length;i++){
            out.append('%').append(hex.charAt((b[i]&255)>>4)).append(hex.charAt(b[i]&15));
        }
        return out.toString();
    }
    static Note user(JSONObject u){
        if(u==null)return null;
        String id=u.optString("id","");if(!digits(id))return null;
        Note n=new Note(id,clip(plain(u.optString("screen_name",id)),80));
        n.body=clip(plain(u.optString("description","")),180);
        return n;
    }
    static void users(JSONArray a,Vector v,int depth){
        if(a==null||depth>3)return;
        for(int i=0;i<a.length()&&v.size()<16;i++){
            JSONObject c=a.optJSONObject(i);if(c==null)continue;
            Note n=user(c.optJSONObject("user"));
            if(n!=null&&index(v,n.uid,true)<0)v.addElement(n);
            users(c.optJSONArray("card_group"),v,depth+1);
        }
    }
    static final int SEARCH=1,PROFILE=2,POSTS=3,COMMENTS=4;
    static Vector parse(byte[] raw,int mode)throws Exception{
        JSONObject root=new JSONObject(new String(raw,"UTF-8"));
        JSONObject d=root.optJSONObject("data");
        if(root.optInt("ok",0)!=1||d==null)throw new IOException("微博未返回数据");
        Vector v=new Vector();
        if(mode==PROFILE){
            Note n=user(d.optJSONObject("userInfo"));if(n!=null)v.addElement(n);
            return v;
        }
        boolean comment=mode==COMMENTS;
        JSONArray a=d.optJSONArray(comment?"data":"cards");
        if(mode==SEARCH){users(a,v,0);return v;}
        if(a==null)return v;
        for(int i=0;i<a.length()&&v.size()<24;i++){
            JSONObject p=a.optJSONObject(i);
            if(p!=null&&!comment)p=p.optJSONObject("mblog");
            if(p==null)continue;
            Note n=user(p.optJSONObject("user"));if(n==null)n=new Note("","微博用户");
            n.id=p.optString("idstr",p.optString("id",""));if(!digits(n.id))continue;
            n.body=plain(p.optString("text",""));
            JSONObject q=p.optJSONObject("retweeted_status");
            if(q!=null){
                Note author=user(q.optJSONObject("user"));
                n.body+="\n\n转发 "+(author==null?"":"@"+author.name+"  ")+plain(q.optString("text",""));
            }
            if(n.body.length()==0)continue;
            String t=p.optString("created_at","");
            n.when=t.length()==30?t.substring(4,16):clip(t,26);
            if(!comment){
                n.stats="评 "+p.optString("comments_count","0")+"   赞 "+p.optString("attitudes_count","0");
                JSONArray pics=p.optJSONArray("pics");if(pics==null&&q!=null)pics=q.optJSONArray("pics");
                if(pics!=null)for(int k=0;k<pics.length()&&k<9;k++){
                    JSONObject pic=pics.optJSONObject(k);
                    String url=pic==null?"":pic.optString("url","");
                    if(url.startsWith("https://")&&url.length()<512&&url.indexOf('\n')<0)n.photo+=url+"\n";
                }
            }
            insert(v,n);
        }
        return v;
    }
    static int index(Vector v,String key,boolean person){
        for(int i=0;i<v.size();i++){
            Note n=(Note)v.elementAt(i);if(key.equals(person?n.uid:n.id))return i;
        }
        return -1;
    }
    static void insert(Vector v,Note n){
        int old=index(v,n.id,false);if(old>=0)v.removeElementAt(old);
        int i=0;
        for(;i<v.size();i++){
            String id=((Note)v.elementAt(i)).id;
            if(n.id.length()>id.length()||(n.id.length()==id.length()&&n.id.compareTo(id)>0))break;
        }
        v.insertElementAt(n,i);
        if(v.size()>80)v.removeElementAt(80);
    }
    void write(DataOutputStream d)throws IOException{
        d.writeUTF(id);d.writeUTF(uid);d.writeUTF(name);d.writeUTF(body);d.writeUTF(when);d.writeUTF(stats);d.writeUTF(photo);
    }
    Note(DataInputStream d)throws IOException{
        id=d.readUTF();uid=d.readUTF();name=d.readUTF();body=d.readUTF();when=d.readUTF();stats=d.readUTF();photo=d.readUTF();
    }
}

package app.mweiboberry;

import java.io.*;
import java.util.Vector;
import org.json.me.*;

final class Note {
    String avatar="", id="", uid="", name="", body="", when="", stats="", photo="";
    String cursor="";
    // Interpret public rankings locally. Never follow a URL supplied by a card.
    private static Vector trends(JSONArray cards){
        Vector list=new Vector();
        if(cards==null)return list;
        for(int i=0;i<cards.length();i++){
            JSONObject section=cards.optJSONObject(i);
            JSONArray group=section==null?null:section.optJSONArray("card_group");
            if(group==null)continue;
            for(int j=0;j<group.length()&&list.size()<50;j++){
                JSONObject item=group.optJSONObject(j);
                if(item==null)continue;
                String key=item.optString("itemid","");
                int start=key.indexOf("realpos:");
                if(start<0)continue;
                int stop=key.indexOf('|',start+8);
                String rank=key.substring(start+8,stop<0?key.length():stop);
                String title=plain(item.optString("desc","")).trim();
                if(!digits(rank)||rank.length()>2||rank.equals("0")||title.length()==0||title.length()>80||index(list,rank,false)>=0)continue;
                Note n=new Note("",title);n.id=rank;
                n.stats=clip(plain(item.optString("desc_extr","")),24);
                list.addElement(n);
            }
            if(!list.isEmpty())break;
        }
        return list;
    }
    static Vector append(Vector existing,Vector incoming){
        Vector all=new Vector();
        for(int i=0;i<existing.size();i++)all.addElement(existing.elementAt(i));
        for(int i=0;i<incoming.size()&&all.size()<60;i++){
            Note n=(Note)incoming.elementAt(i);
            if(index(all,n.id,false)<0)all.addElement(n);
        }
        return all;
    }
    String bio="",counts="";

    static boolean newer(String a,String b){
        return a.length()>b.length()||a.length()==b.length()&&a.compareTo(b)>0;
    }
    int photos(){
        int count=0;
        for(int i=0;i<photo.length();i++)if(photo.charAt(i)=='\n')count++;
        return Math.min(count,9);
    }
    boolean truncated(){
        int q=body.indexOf("\n\n转发 ");
        String main=q<0?body:body.substring(0,q);
        return main.endsWith("全文")||main.endsWith("展开全文");
    }
    static String expanded(byte[] raw,String id)throws Exception{
        String html=new String(raw,"UTF-8");
        int start=html.indexOf("\"status\"");
        int a=start<0?-1:html.indexOf('{',start+8);
        if(a>=0&&a-start<48){
            boolean quoted=false;
            int level=0;
            for(int i=a;i<html.length();i++){
                char c=html.charAt(i);
                if(quoted&&c=='\\'){i++;continue;}
                if(c=='"')quoted=!quoted;
                if(quoted)continue;
                if(c=='{')level++;
                if(c=='}'&&--level==0){
                    JSONObject p=new JSONObject(html.substring(a,i+1));
                    if(!id.equals(p.optString("idstr",p.optString("id",""))))break;
                    String text=plain(p.optString("text",""),12000);
                    if(text.length()==0||text.endsWith("...全文"))break;
                    return text;
                }
            }
        }
        throw new IOException("暂无完整正文");
    }
    static Vector links(String s){
        Vector v=new Vector();
        for(int i=0;i<s.length()&&v.size()<12;i++){
            char c=s.charAt(i);
            if(c!='#'&&c!='@')continue;
            int j=i+1;
            if(c=='#'){
                j=s.indexOf('#',j);
                if(j<0||j==i+1||j-i>46)continue;
                j++;
            }else{
                while(j<s.length()&&j-i<45){
                    char x=s.charAt(j);
                    if(!(x=='_'||x=='-'||x>='0'&&x<='9'||x>='a'&&x<='z'||x>='A'&&x<='Z'||x>=0x3400&&x<=0x9fff))break;
                    j++;
                }
                if(j==i+1)continue;
            }
            String link=s.substring(i,j);
            if(!v.contains(link))v.addElement(link);
            i=j-1;
        }
        return v;
    }
    static void cards(JSONArray a,Vector out,int depth){
        if(a==null||depth>3)return;
        for(int i=0;i<a.length()&&out.size()<24;i++){
            JSONObject c=a.optJSONObject(i);if(c==null)continue;
            JSONObject p=c.optJSONObject("mblog");
            if(p!=null)out.addElement(p);
            cards(c.optJSONArray("card_group"),out,depth+1);
        }
    }
    static String reply(JSONObject c){
        JSONObject u=c.optJSONObject("user");
        String name=u==null?"微博用户":u.optString("screen_name","微博用户");
        return "@"+name+"  "+clip(plain(c.optString("text","")),240);
    }
    Note(){}
    Note(String user,String label){uid=user;name=label;}
    static boolean digits(String s){
        if(s==null||s.length()==0||s.length()>22)return false;
        for(int i=0;i<s.length();i++)if(s.charAt(i)<'0'||s.charAt(i)>'9')return false;
        return true;
    }
    static String clip(String s,int max){return s.length()>max?s.substring(0,max-1)+"…":s;}
    static String plain(String s){return plain(s,3200);}
    static String plain(String s,int limit){
        StringBuffer out=new StringBuffer();
        for(int i=0;i<s.length()&&out.length()<limit;i++){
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
        String face=u.optString("profile_image_url","");
        if(face.startsWith("https://")&&face.length()<768)n.avatar=face;
        n.body=clip(plain(u.optString("description","")),180);
        n.bio=n.body;
        if(u.has("followers_count")||u.has("statuses_count"))
            n.counts="关注 "+u.optString("follow_count","—")+"    粉丝 "+u.optString("followers_count","—")+"    微博 "+u.optString("statuses_count","—");
        return n;
    }
    String picture(int index){
        int start=0;
        for(int i=0;i<=index;i++){
            int end=photo.indexOf('\n',start);
            if(end<0)return "";
            if(i==index)return photo.substring(start,end);
            start=end+1;
        }
        return "";
    }
    static String square(String url){
        int slash=url.indexOf('/',8);
        if(slash<0)return url;
        int end=url.indexOf('/',slash+1);
        if(end<0)return url;
        String size=url.substring(slash+1,end);
        if(!(size.startsWith("orj")||size.startsWith("mw")||size.equals("large")||size.equals("thumbnail")||size.equals("bmiddle")))return url;
        return url.substring(0,slash)+"/square"+url.substring(end);
    }
    static String shortTime(String t){
        if(t.length()!=30)return clip(t,24);
        int key="JanFebMarAprMayJunJulAugSepOctNovDec".indexOf(t.substring(4,7));
        if(key<0)return t.substring(4,16);
        return (key/3+1)+"月"+t.substring(8,10)+"日 "+t.substring(11,16);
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
    static final int SEARCH=1,PROFILE=2,POSTS=3,COMMENTS=4,TOPIC=5,HOT=6,TRENDS=7,POPULAR=8;
    static Vector parse(byte[] raw,int mode)throws Exception{
        JSONObject root=new JSONObject(new String(raw,"UTF-8"));
        JSONObject d=mode==HOT?root:root.optJSONObject("data");
        if(root.optInt("ok",0)!=1||d==null)throw new IOException("微博未返回数据");
        Vector v=new Vector();
        if(mode==PROFILE){
            Note n=user(d.optJSONObject("userInfo"));if(n!=null)v.addElement(n);
            return v;
        }
        boolean comment=mode==COMMENTS||mode==HOT;
        JSONArray a=d.optJSONArray(comment?"data":"cards");
        if(mode==TRENDS)return trends(a);
        JSONObject info=d.optJSONObject("cardlistInfo");
        String cursor=info==null?"":info.optString("since_id","");
        if(mode==SEARCH){users(a,v,0);return v;}
        if(a==null)return v;
        Vector items=new Vector();
        if(!comment)cards(a,items,mode==TOPIC?0:3);
        for(int i=0;i<(comment?a.length():items.size())&&v.size()<24;i++){
            JSONObject p=comment?a.optJSONObject(i):(JSONObject)items.elementAt(i);
            if(p==null)continue;
            Note n=user(p.optJSONObject("user"));if(n==null)n=new Note("","微博用户");
            n.id=p.optString("idstr",p.optString("id",""));if(!digits(n.id))continue;
            n.body=plain(p.optString("text",""));
            if(!comment&&"true".equals(p.optString("isLongText",""))&&!n.body.endsWith("全文")&&n.body.endsWith("..."))n.body+="全文";
            JSONObject q=p.optJSONObject("retweeted_status");
            if(q!=null){
                Note author=user(q.optJSONObject("user"));
                n.body+="\n\n转发 "+(author==null?"":"@"+author.name+"  ")+plain(q.optString("text",""));
            }
            if(n.body.length()==0)continue;
            String t=p.optString("created_at","");
            n.when=shortTime(t);
            if(comment){
                JSONObject parent=p.optJSONObject("reply_comment");
                if(parent!=null)n.body+="\n\n回复 "+reply(parent);
                JSONArray children=p.optJSONArray("comments");
                if(children!=null)for(int j=0;j<children.length()&&j<3;j++){
                    JSONObject child=children.optJSONObject(j);
                    if(child!=null)n.body+="\n    "+reply(child);
                }
                n.stats="赞 "+p.optString("like_counts",p.optString("like_count","0"));
                n.counts=d.optString("max","1");
            }else{
                n.stats="转发 "+p.optString("reposts_count","0")+"    评论 "+p.optString("comments_count","0")+"   赞 "+p.optString("attitudes_count","0");
                JSONArray pics=p.optJSONArray("pics");if(pics==null&&q!=null)pics=q.optJSONArray("pics");
                if(pics!=null)for(int k=0;k<pics.length()&&k<9;k++){
                    JSONObject pic=pics.optJSONObject(k);
                    String url=pic==null?"":pic.optString("url","");
                    if(url.startsWith("https://")&&url.length()<512&&url.indexOf('\n')<0)n.photo+=url+"\n";
                }
            }
            if(comment||mode==TOPIC||mode==POPULAR){if(index(v,n.id,false)<0)v.addElement(n);}else insert(v,n);
        }
        if(!v.isEmpty()&&digits(cursor))((Note)v.firstElement()).cursor=cursor;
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

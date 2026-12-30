package app.mweiboberry;
import java.io.*;
import java.util.Vector;
import javax.microedition.rms.RecordStore;

final class Shelf {
    final Vector following=new Vector(),saved=new Vector(),recent=new Vector();
    private Vector[] lists={following,saved,recent};
    volatile String error="";
    final Thumbs thumbs=new Thumbs();
    final Vector history=new Vector();
    final java.util.Hashtable groups=new java.util.Hashtable();
    static final String[] labels={"未分组","特别关注","资讯","兴趣","朋友"};
    boolean locked;
    Vector ranks=new Vector(),popular=new Vector();
    long ranksTime,popularTime;
    void searched(String term){
        synchronized(history){
            history.removeElement(term);history.insertElementAt(term,0);
            if(history.size()>10)history.removeElementAt(10);
        }
    }
    int group(String uid){
        Integer i=(Integer)groups.get(uid);
        return i==null?0:i.intValue();
    }
    void assign(String uid,int g){
        if(g<=0)groups.remove(uid);
        else if(g<labels.length&&Note.index(following,uid,true)>=0)groups.put(uid,new Integer(g));
    }
    Vector local(String term,int group,boolean includeSaved){
        Vector result=new Vector();
        String filter=term.trim().toLowerCase();
        for(int j=0;j<(includeSaved?2:1);j++){
            Vector src=j==0?recent:saved;
            for(int i=0;i<src.size();i++){
                Note n=(Note)src.elementAt(i);
                if(j==0&&Note.index(following,n.uid,true)<0)continue;
                if(group>=0&&group(n.uid)!=group)continue;
                if(filter.length()>0&&n.body.toLowerCase().indexOf(filter)<0&&n.name.toLowerCase().indexOf(filter)<0)continue;
                if(j==0)result.addElement(n);
                else{
                    int existing=Note.index(result,n.id,false);
                    if(existing<0)result.addElement(n);
                    else if(n.body.length()>((Note)result.elementAt(existing)).body.length())result.setElementAt(n,existing);
                }
            }
        }
        return result;
    }
    void readExtras(DataInputStream in)throws IOException{
        if(in.available()==0)return;
        if(in.readInt()!=0x57423330)throw new IOException();
        Look.spacing=Math.min(2,in.readUnsignedByte());
        int count=in.readUnsignedByte();
        if(count>10)throw new IOException();
        for(int i=0;i<count;i++)history.addElement(in.readUTF());
        count=in.readUnsignedByte();
        if(count>12)throw new IOException();
        for(int i=0;i<count;i++)assign(in.readUTF(),in.readUnsignedByte());
        if(in.available()>0)Look.manual=in.readBoolean();
    }
    void writeExtras(DataOutputStream out)throws IOException{
        out.writeInt(0x57423330);out.writeByte(Look.spacing);
        synchronized(history){
            out.writeByte(history.size());
            for(int i=0;i<history.size();i++)out.writeUTF((String)history.elementAt(i));
        }
        synchronized(following){
            out.writeByte(following.size());
            for(int i=0;i<following.size();i++){
                String uid=((Note)following.elementAt(i)).uid;
                out.writeUTF(uid);out.writeByte(group(uid));
            }
        }
        out.writeBoolean(Look.manual);
    }
    int changes,theme;
    volatile String readId="";
    volatile boolean initialized;
    private final Vector pages=new Vector(),names=new Vector(),times=new Vector();
    boolean fresh(String uid){
        int i=names.indexOf(uid);
        if(i<0)return false;
        long age=System.currentTimeMillis()-((Long)times.elementAt(i)).longValue();
        return age>=0&&age<90000;
    }
    Vector cached(String uid){
        int i=names.indexOf(uid);
        if(i>=0)return (Vector)pages.elementAt(i);
        Vector result=new Vector();
        for(i=0;i<recent.size();i++){
            Note n=(Note)recent.elementAt(i);
            if(uid.equals(n.uid))result.addElement(n);
        }
        return result;
    }
    void merge(Vector posts){
        boolean changed=false;
        for(int j=0;j<posts.size();j++){
            Note n=(Note)posts.elementAt(j);
            int pos=Note.index(recent,n.id,false);
            if(pos>=0){
                Note old=(Note)recent.elementAt(pos);
                if(old.uid.equals(n.uid)&&old.name.equals(n.name)&&old.avatar.equals(n.avatar)
                    &&old.when.equals(n.when)&&old.body.equals(n.body)&&old.photo.equals(n.photo)
                    &&old.stats.equals(n.stats))continue;
                recent.setElementAt(n,pos);
            }else{
                if(recent.size()==80){
                    String last=((Note)recent.lastElement()).id;
                    if(n.id.length()<last.length()||n.id.length()==last.length()&&n.id.compareTo(last)<0)continue;
                }
                Note.insert(recent,n);
            }
            changed=true;
        }
        if(changed)changes++;
    }
    void remember(String uid,Vector posts){
        if(posts.isEmpty())return;
        int i=names.indexOf(uid);
        if(i<0&&names.size()>=5)i=names.size()-1;
        if(i>=0){names.removeElementAt(i);pages.removeElementAt(i);times.removeElementAt(i);}
        names.insertElementAt(uid,0);pages.insertElementAt(posts,0);
        times.insertElementAt(new Long(System.currentTimeMillis()),0);
        if(Note.index(following,uid,true)>=0)merge(posts);
    }
    // Keep the 0.1.2 prefix intact. Older records end before the optional avatar table.
    private void readFaces(DataInputStream in)throws IOException{
        if(in.available()==0||in.readInt()!=0x57424631)return;
        int count=in.readUnsignedByte();
        for(int i=0;i<count;i++){
            String uid=in.readUTF(),face=in.readUTF();
            for(int j=0;j<lists.length;j++)for(int k=0;k<lists[j].size();k++){
                Note n=(Note)lists[j].elementAt(k);
                if(uid.equals(n.uid))n.avatar=face;
            }
        }
    }
    synchronized void read(){
        RecordStore db=null;
        try{
            db=RecordStore.openRecordStore("wb01",true);
            if(db.getNumRecords()==0)return;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(db.getRecord(1)));
            for(int i=0;i<lists.length;i++){
                int n=in.readUnsignedByte();
                for(int j=0;j<n;j++)lists[i].addElement(new Note(in));
            }
            readFaces(in);
            if(in.available()>=10&&in.readInt()==0x57423230){
                Look.size=Math.min(2,in.readUnsignedByte());Look.quality=Math.min(2,in.readUnsignedByte());
                Look.night=in.readBoolean();Look.save=in.readBoolean();
                readId=in.readUTF();initialized=Note.digits(readId);readExtras(in);
            }
        }catch(Exception e){locked=true;error="本地记录读取失败，已暂停写入";}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignore){}}
    }
    synchronized void store(){
        if(locked)return;
        RecordStore db=null;
        try{
            ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(b);
            java.util.Hashtable faces=new java.util.Hashtable();
            for(int i=0;i<lists.length;i++){
                Vector v=lists[i];
                synchronized(v){
                    out.writeByte(v.size());
                    for(int j=0;j<v.size();j++){
                        Note n=(Note)v.elementAt(j);n.write(out);
                        if(n.avatar.length()>0){
                            int q=n.avatar.indexOf('?');
                            faces.put(n.uid,q<0?n.avatar:n.avatar.substring(0,q));
                        }
                    }
                }
            }
            out.writeInt(0x57424631);out.writeByte(faces.size());
            java.util.Enumeration ids=faces.keys();
            while(ids.hasMoreElements()){
                String uid=(String)ids.nextElement();
                out.writeUTF(uid);out.writeUTF((String)faces.get(uid));
            }
            out.writeInt(0x57423230);out.writeByte(Look.size);out.writeByte(Look.quality);
            out.writeBoolean(Look.night);out.writeBoolean(Look.save);out.writeUTF(readId);writeExtras(out);
            byte[] data=b.toByteArray();
            db=RecordStore.openRecordStore("wb01",true);
            if(db.getNumRecords()==0)db.addRecord(data,0,data.length);
            else db.setRecord(1,data,0,data.length);
            error="";
        }catch(Exception e){error="存储失败，本次更改仅在内存中保留";}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignore){}}
    }
}

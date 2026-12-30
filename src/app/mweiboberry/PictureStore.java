package app.mweiboberry;

import java.io.*;
import javax.microedition.rms.RecordStore;

/** Private RMS, independent of subscriptions. Two slots per bucket, no index
 * rewrite. Record ids are stable because slots are never deleted. */
final class PictureStore {
    static final int LIMIT=12288, SLOTS=64;
    static final long AGE=7L*86400000L;
    private static final String NAME="wbPics1";
    private static final int MAGIC=0x57425031;
    static String key(String url){
        int q=url.indexOf('?');
        return q<0?url:url.substring(0,q);
    }
    private int first(String key){return 1+2*((key.hashCode()&0x7fffffff)%(SLOTS/2));}
    private void close(RecordStore db){
        if(db!=null)try{db.closeRecordStore();}catch(Exception ignored){}
    }
    private long stamp(byte[] data){
        if(data==null||data.length<16)return 0;
        try{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
            return in.readInt()==MAGIC?in.readLong():0;
        }catch(IOException e){return 0;}
    }
    private byte[] read(RecordStore db,int id)throws Exception{
        if(id>db.getNumRecords()||db.getRecordSize(id)>LIMIT+1024)return null;
        return db.getRecord(id);
    }
    synchronized byte[] get(String key,long now){
        RecordStore db=null;
        try{
            db=RecordStore.openRecordStore(NAME,true);
            int base=first(key);
            for(int i=base;i<base+2;i++){
                byte[] record=read(db,i);
                long time=stamp(record);
                if(time<=0||time>now||now-time>=AGE)continue;
                try{
                    DataInputStream in=new DataInputStream(new ByteArrayInputStream(record));
                    in.readInt();in.readLong();
                    if(!key.equals(in.readUTF()))continue;
                    int n=in.readUnsignedShort();
                    if(n<1||n>LIMIT||n!=in.available())continue;
                    byte[] bytes=new byte[n];in.readFully(bytes);return bytes;
                }catch(IOException bad){}
            }
        }catch(Exception ignored){}finally{close(db);}
        return null;
    }
    synchronized void put(String key,byte[] bytes,long now){
        if(bytes.length==0||bytes.length>LIMIT||key.length()>768||key.indexOf('?')>=0)return;
        RecordStore db=null;
        try{
            ByteArrayOutputStream buf=new ByteArrayOutputStream(bytes.length+128);
            DataOutputStream out=new DataOutputStream(buf);
            out.writeInt(MAGIC);out.writeLong(now);out.writeUTF(key);
            out.writeShort(bytes.length);out.write(bytes);
            byte[] data=buf.toByteArray();
            if(data.length>LIMIT+1024)return;
            db=RecordStore.openRecordStore(NAME,true);
            int id=first(key);
            long a=stamp(read(db,id)),b=stamp(read(db,id+1));
            if(a>0&&a<=now&&(b<a||b>now))id++;
            // Reserve fixed IDs lazily. Empty slots take one byte each.
            byte[] pad=new byte[1];
            for(int j=db.getNumRecords()+1;j<id;j++)db.addRecord(pad,0,1);
            if(db.getNumRecords()<id)db.addRecord(data,0,data.length);
            else db.setRecord(id,data,0,data.length);
        }catch(Exception ignored){}finally{close(db);}
    }
}

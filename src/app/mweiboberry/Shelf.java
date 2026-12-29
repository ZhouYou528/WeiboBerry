package app.mweiboberry;
import java.io.*;
import java.util.Vector;
import javax.microedition.rms.RecordStore;

final class Shelf {
    final Vector following=new Vector(),saved=new Vector(),recent=new Vector();
    private Vector[] lists={following,saved,recent};
    String error="";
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
        }catch(Exception e){error="本地记录读取失败";}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignore){}}
    }
    synchronized void store(){
        RecordStore db=null;
        try{
            ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(b);
            for(int i=0;i<lists.length;i++){
                Vector v=lists[i];
                synchronized(v){
                    out.writeByte(v.size());
                    for(int j=0;j<v.size();j++)((Note)v.elementAt(j)).write(out);
                }
            }
            byte[] data=b.toByteArray();
            db=RecordStore.openRecordStore("wb01",true);
            if(db.getNumRecords()==0)db.addRecord(data,0,data.length);
            else db.setRecord(1,data,0,data.length);
            error="";
        }catch(Exception e){error="存储失败，本次更改仅在内存中保留";}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignore){}}
    }
}

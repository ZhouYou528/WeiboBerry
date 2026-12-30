package app.mweiboberry;

import java.util.Vector;
import net.rim.device.api.system.Bitmap;
import net.rim.device.api.system.EncodedImage;
import net.rim.device.api.ui.Field;

/** Separate local and remote queues: a stalled socket cannot block warm images. */
final class Thumbs {
    private final PictureStore store=new PictureStore();
    private final Vector keys=new Vector(), images=new Vector(), failed=new Vector();
    private final Lane disk=new Lane(false), net=new Lane(true);
    private static final class Item {
        String url,key,path;
        Reader page;
        Vector rows=new Vector();
        int size;
        Item(String u,String k,String p,Reader r,int s){url=u;key=k;path=p;page=r;size=s;}
        boolean stale(){return page.hidden||page.closed||page.app.away;}
        void watch(Field f){
            if(!rows.contains(f)){
                if(rows.size()>=16)rows.removeElementAt(0);
                rows.addElement(f);
            }
        }
    }
    synchronized void warm(String url,Reader page,int size){
        if(page.hidden||page.closed||page.app.away||disk.queue.size()>1||url.length()==0||size<=0||size>80)return;
        String path=PictureStore.key(url),key=size+":"+path;
        if(keys.contains(key)||failed.contains(key)||disk.find(key)!=null||net.find(key)!=null)return;
        disk.offer(new Item(url,key,path,page,size));
    }
    synchronized Bitmap get(String url,Reader page,int size,ImageRow row){
        if(url.length()==0||size<1||size>80)return null;
        String path=PictureStore.key(url),key=size+":"+path;
        int i=keys.indexOf(key);
        if(i>=0){
            Bitmap b=(Bitmap)images.elementAt(i);
            if(i>0){keys.removeElementAt(i);images.removeElementAt(i);keys.insertElementAt(key,0);images.insertElementAt(b,0);}
            return b;
        }
        if(page.hidden||page.closed||page.app.away||failed.contains(key))return null;
        Item item=disk.find(key);
        if(item==null)item=net.find(key);
        if(item==null){
            item=new Item(url,key,path,page,size);
            disk.offer(item);
        }
        item.watch(row);
        return null;
    }
    synchronized void cancel(Reader page){disk.cancel(page);net.cancel(page);}
    synchronized void retry(){failed.removeAllElements();}
    private Bitmap decode(Item item,byte[] b)throws Exception{
        EncodedImage e=EncodedImage.createEncodedImage(b,0,b.length);
        if(e==null||e.getWidth()<1||e.getHeight()<1||(long)e.getWidth()*e.getHeight()>360000)return null;
        Bitmap src=e.getBitmap();
        int w=src.getWidth(),h=src.getHeight(),side=Math.min(w,h);
        if(w==item.size&&h==item.size)return src;
        Bitmap dst=new Bitmap(item.size,item.size);
        src.scaleInto((w-side)/2,(h-side)/2,side,side,dst,0,0,item.size,item.size,Bitmap.FILTER_BILINEAR);
        return dst;
    }
    private final class Lane implements Runnable {
        final boolean remote;
        final Vector queue=new Vector();
        boolean running;
        Item current;
        Web active;
        Lane(boolean online){remote=online;}
        Item find(String key){
            if(current!=null&&current.key.equals(key))return current;
            for(int i=0;i<queue.size();i++){
                Item it=(Item)queue.elementAt(i);
                if(it.key.equals(key)){
                    if(i>0){queue.removeElementAt(i);queue.insertElementAt(it,0);}
                    return it;
                }
            }
            return null;
        }
        void offer(Item it){
            if(queue.size()>=16)queue.removeElementAt(queue.size()-1);
            queue.insertElementAt(it,0);
            if(!running){
                running=true;
                try{new Thread(this).start();}
                catch(Throwable e){running=false;queue.removeAllElements();}
            }
        }
        void cancel(Reader page){
            for(int i=queue.size()-1;i>=0;i--)if(((Item)queue.elementAt(i)).page==page)queue.removeElementAt(i);
            if(current!=null&&current.page==page){
                if(active!=null)active.stop();
                current=null;
            }
        }
        public void run(){
            while(true){
                final Item it;
                synchronized(Thumbs.this){
                    if(queue.isEmpty()){running=false;return;}
                    it=(Item)queue.elementAt(0);queue.removeElementAt(0);
                    if(it.stale())continue;
                    current=it;active=remote?new Web():null;
                }
                Bitmap b=null;byte[] bytes=null;
                try{
                    bytes=remote?active.photo(it.url,96*1024):store.get(it.path,System.currentTimeMillis());
                    if(bytes!=null)b=decode(it,bytes);
                }catch(OutOfMemoryError low){
                    synchronized(Thumbs.this){images.removeAllElements();keys.removeAllElements();queue.removeAllElements();}
                }catch(Throwable ignored){}
                synchronized(Thumbs.this){
                    active=null;
                    if(current!=it)continue;
                    current=null;
                    if(it.stale())continue;
                    if(b==null){
                        if(!remote){if(!it.page.offline&&!it.rows.isEmpty())net.offer(it);continue;}
                        if(failed.size()>=32)failed.removeElementAt(0);
                        failed.addElement(it.key);continue;
                    }
                    if(keys.size()>=32){keys.removeElementAt(31);images.removeElementAt(31);}
                    keys.insertElementAt(it.key,0);images.insertElementAt(b,0);
                }
                if(!it.rows.isEmpty())it.page.app.invokeLater(new Runnable(){public void run(){
                    if(it.stale())return;
                    for(int j=0;j<it.rows.size();j++){
                        ImageRow row=(ImageRow)it.rows.elementAt(j);
                        if(row.getManager()!=null)row.repaintImage();
                    }
                }});
                if(remote)try{store.put(it.path,bytes,System.currentTimeMillis());}catch(OutOfMemoryError low){}
            }
        }
    }
}

abstract class ImageRow extends Field {
    ImageRow(long style){super(style);}
    final void repaintImage(){invalidate();}
}

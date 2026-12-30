package app.mweiboberry;

import java.io.*;
import javax.microedition.io.Connector;
import javax.microedition.io.file.FileConnection;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.container.MainScreen;
import net.rim.device.api.system.Bitmap;
import net.rim.device.api.system.EncodedImage;
import net.rim.device.api.system.Display;
import net.rim.device.api.system.GIFEncodedImage;

/** One visible photo. Network, scaling and saving stay off the event thread. */
final class Gallery extends MainScreen {
    final Starter app;
    final Note post;
    final Canvas canvas=new Canvas();
    int index,zoom=1,x,y;
    String message="";
    byte[] raw;
    Bitmap image;
    volatile Job current;
    boolean saving,closed;
    Gallery(Starter a,Note n,String url){
        app=a;post=n;
        for(int i=0;i<n.photos();i++)if(n.picture(i).equals(url))index=i;
        add(canvas);start();
    }
    void start(){
        motion=null;
        if(current!=null)current.web.stop();
        message=raw==null?"正在载入图片…":"正在缩放…";
        current=new Job();new Thread(current).start();canvas.redraw();
    }
    void move(int step){
        int i=index+step;
        if(i<0||i>=post.photos())return;
        index=i;raw=null;image=null;zoom=1;start();
    }
    void command(int cmd){
        if(cmd==0)move(-1);
        if(cmd==1){
            if(current==null){zoom=raw==null||zoom==3?1:zoom+1;start();}
        }
        if(cmd==2)savePicture();
        if(cmd==3)move(1);
        if(cmd==4)onClose();
    }
    protected boolean keyChar(char k,int status,int time){
        char c=Character.toLowerCase(k);
        if(c=='n')move(1);
        else if(c=='p')move(-1);
        else if(c=='z'||c==' ')command(1);
        else if(c=='s')savePicture();
        else if(c=='r'&&current==null){raw=null;image=null;zoom=1;start();}
        else return super.keyChar(k,status,time);
        return true;
    }
    public boolean onClose(){
        closed=true;motion=null;
        if(current!=null)current.web.stop();
        current=null;image=null;raw=null;
        return super.onClose();
    }
    public boolean isDirty(){return false;}
    // Decode one frame at a time. The native decoder exposes partial frames.
    volatile Animation motion;
    private final class Animation implements Runnable {
        final GIFEncodedImage gif;
        final int w,h;
        Bitmap buffer,restore;
        int frame;
        volatile boolean waiting;
        Animation(GIFEncodedImage g){gif=g;w=g.getWidth();h=g.getHeight();}
        void copy(Bitmap to,Bitmap from){Graphics.create(to).drawBitmap(0,0,w,h,from,0,0);}
        void clear(int x,int y,int width,int height){
            Graphics g=Graphics.create(buffer);g.setColor(0x080d12);g.fillRect(x,y,width,height);
        }
        public void run(){
            try{
                buffer=new Bitmap(w,h);
                while(motion==this){
                    if(app.away||waiting){Thread.sleep(100);continue;}
                    if(frame==0)clear(0,0,w,h);
                    else{
                        int p=frame-1,t=gif.getFrameTransition(p);
                        if(t==GIFEncodedImage.TRANSITION_REPLACE)clear(gif.getFrameLeft(p),gif.getFrameTop(p),gif.getFrameWidth(p),gif.getFrameHeight(p));
                        if(t==GIFEncodedImage.TRANSITION_RESTORE_TO_PREVIOUS&&restore!=null)copy(buffer,restore);
                    }
                    if(gif.getFrameTransition(frame)==GIFEncodedImage.TRANSITION_RESTORE_TO_PREVIOUS){
                        if(restore==null)restore=new Bitmap(w,h);
                        copy(restore,buffer);
                    }
                    Graphics.create(buffer).drawBitmap(gif.getFrameLeft(frame),gif.getFrameTop(frame),
                        gif.getFrameWidth(frame),gif.getFrameHeight(frame),gif.getBitmap(frame),0,0);
                    int delay=Math.max(90,Math.min(5000,gif.getFrameDelay(frame)*10));
                    waiting=true;
                    app.invokeLater(new Runnable(){public void run(){
                        try{
                            if(motion==Animation.this&&image!=null){copy(image,buffer);canvas.redraw();}
                        }catch(Throwable error){if(motion==Animation.this)motion=null;}
                        finally{waiting=false;}
                    }});
                    frame=(frame+1)%gif.getFrameCount();
                    Thread.sleep(delay);
                }
            }catch(Throwable ignored){if(motion==this)motion=null;}
        }
    }
    private final class Job implements Runnable {
        final Web web=new Web();
        final String url=post.picture(index);
        final int factor=zoom;
        byte[] bytes=raw;
        Bitmap result;
        GIFEncodedImage animated;
        public void run(){
            try{
                if(bytes==null){
                    String target=Look.image(url);
                    try{bytes=web.photo(target);}
                    catch(IOException e){
                        if(target.equals(url)||current!=this||web.failure.indexOf("403")>=0)throw e;
                        bytes=web.photo(url);
                    }
                }
                if(current!=this)return;
                EncodedImage e=EncodedImage.createEncodedImage(bytes,0,bytes.length);
                if(e==null||e.getWidth()<1||e.getHeight()<1||(long)e.getWidth()*e.getHeight()>4000000L)throw new IOException();
                int w=Display.getWidth(),h=Display.getHeight()-44;
                int scale=(int)Math.max(((long)e.getWidth()<<16)/(w*factor),((long)e.getHeight()<<16)/(h*factor));
                scale=Math.max(32768,scale);
                while(((long)e.getWidth()*65536/scale)*((long)e.getHeight()*65536/scale)>1050000L)scale+=4096;
                if(factor==1&&e instanceof GIFEncodedImage&&e.getWidth()<=w&&e.getHeight()<=h&&e.getFrameCount()>1&&e.getFrameCount()<=60){
                    result=new Bitmap(e.getWidth(),e.getHeight());
                    Graphics.create(result).drawBitmap(0,0,e.getFrameWidth(0),e.getFrameHeight(0),e.getBitmap(0),0,0);
                    animated=(GIFEncodedImage)e;
                }else result=e.scaleImage32(scale,scale).getBitmap();
            }catch(Throwable err){}
            app.invokeLater(new Runnable(){public void run(){
                if(current!=Job.this||closed)return;
                current=null;
                if(result==null){message="图片加载失败 · 按 R 重试";zoom=1;}
                else{image=result;raw=bytes;x=Math.max(0,(image.getWidth()-Display.getWidth())/2);y=Math.max(0,(image.getHeight()-Display.getHeight()+44)/2);message="";}
                if(animated!=null&&result!=null){
                    try{motion=new Animation(animated);new Thread(motion).start();}
                    catch(Throwable low){motion=null;}
                }
                canvas.redraw();
            }});
        }
    }
    void savePicture(){
        if(saving||raw==null||current!=null||!Note.digits(post.id))return;
        final byte[] data=raw;
        final int position=index;
        saving=true;message="保存中…";canvas.redraw();
        new Thread(new Runnable(){
            String text="保存失败，请检查空间和权限";
            public void run(){
                try{
                    String ext=(data[0]&255)==255?".jpg":(data[0]&255)==137?".png":data[0]=='G'?".gif":null;
                    if(ext!=null)text=write("WB-"+post.id+"-"+(position+1)+"-"+System.currentTimeMillis()+ext,data);
                }catch(Throwable ignored){}
                app.invokeLater(new Runnable(){public void run(){
                    saving=false;
                    if(!closed&&position==index){message=text;canvas.redraw();}
                }});
            }
        }).start();
    }
    static String write(String name,byte[] data)throws IOException{
        String[] paths={"file:///SDCard/","file:///store/home/user/pictures/"};
        for(int i=0;i<paths.length;i++){
            FileConnection f=null;boolean created=false,done=false;
            try{
                f=(FileConnection)Connector.open(paths[i]+name+".part",Connector.READ_WRITE);
                if(f.exists())continue;
                f.create();created=true;
                OutputStream out=f.openOutputStream();
                try{out.write(data);out.flush();}finally{out.close();}
                if(f.fileSize()!=data.length)throw new IOException();
                f.rename(name);done=true;
                return (i==0?"已保存至存储卡 / ":"已保存至手机图片 / ")+name;
            }catch(Exception ignored){}
            finally{
                if(f!=null){
                    if(created&&!done)try{f.delete();}catch(Exception ignored){}
                    try{f.close();}catch(Exception ignored){}
                }
            }
        }
        throw new IOException();
    }
    final class Canvas extends Field {
        Canvas(){super(Field.FOCUSABLE);}
        void redraw(){invalidate();}
        protected void layout(int w,int h){setExtent(w,Math.min(h,Display.getHeight()));}
        protected void drawFocus(Graphics g,boolean active){}
        protected void paint(Graphics g){
            int w=getWidth(),h=getHeight()-44;
            g.setColor(0x080d12);g.fillRect(0,0,w,h);
            if(image!=null){
                int iw=image.getWidth(),ih=image.getHeight();
                x=Math.min(Math.max(0,iw-w),Math.max(x,0));
                y=Math.min(Math.max(0,ih-h),Math.max(y,0));
                g.drawBitmap(Math.max(0,(w-iw)/2),Math.max(0,(h-ih)/2),Math.min(w,iw),Math.min(h,ih),image,x,y);
            }
            g.setFont(getFont().derive(Font.PLAIN,18));
            String label=(index+1)+"/"+post.photos()+"  "+message;
            int width=Math.min(w,g.getFont().getAdvance(label)+14);
            g.setColor(0x122330);g.fillRect(0,0,width,29);
            g.setColor(0xffffff);g.drawText(label,7,4,DrawStyle.ELLIPSIS,width-8);
            String[] titles={"上张 P",raw==null?"重试":"缩放 Z","保存 S","下张 N","返回"};
            g.setColor(0x20394e);g.fillRect(0,h,w,44);
            for(int i=0;i<5;i++){
                g.setColor(0x496377);g.drawLine(i*w/5,h,i*w/5,h+44);
                g.setColor(i==0&&index==0||i==3&&index==post.photos()-1?0x8ea3b4:0xffffff);
                g.drawText(titles[i],i*w/5,h+10,DrawStyle.HCENTER,w/5);
            }
        }
        protected boolean navigationClick(int status,int time){command(1);return true;}
        protected boolean navigationMovement(int dx,int dy,int status,int time){
            if(zoom==1){if(dx!=0)move(dx>0?1:-1);}
            else{x+=dx*32;y+=dy*32;invalidate();}
            return true;
        }
        protected boolean touchEvent(TouchEvent e){
            if(e.getEvent()!=TouchEvent.CLICK)return super.touchEvent(e);
            int px=e.getX(1),py=e.getY(1);
            if(px<0||py<0||px>=getWidth()||py>=getHeight())return false;
            if(py>=getHeight()-44)command(px*5/getWidth());
            else if(px<getWidth()/4)move(-1);
            else if(px>getWidth()*3/4)move(1);
            else command(1);
            return true;
        }
    }
}

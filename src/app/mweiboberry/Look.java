package app.mweiboberry;
import net.rim.device.api.ui.*;

final class Look {
    static volatile boolean night,save,manual;
    static volatile int size=1,quality=1,spacing=1;
    static int gap(){return 1+spacing*2;}
    static int height(){return 19+size*3;}
    static int paper(){return night?0x15212b:0xffffff;}
    static int selected(){return night?0x233e53:0xe4f3ff;}
    static int ink(){return night?0xdce7ee:0x202830;}
    static int link(){return night?0x80c5ff:0x16669c;}
    static int muted(){return night?0xa6b9c9:0x596f80;}
    static int rule(){return night?0x344955:0xc9d7de;}
    static int inset(){return night?0x202f3b:0xf1f3f5;}
    static void gradient(Graphics g,int w,int h,int top,int bottom){
        for(int i=0;i<h;i++){
            int t=i*256/h,s=256-t;
            int rgb=((((top>>16)*s+(bottom>>16)*t)>>8)<<16)
                |((((top>>8)&255)*s+((bottom>>8)&255)*t)&0xff00)
                |(((top&255)*s+(bottom&255)*t)>>8);
            g.setColor(rgb);g.drawLine(0,i,w-1,i);
        }
    }
    static String image(String url){
        if(quality==1)return url;
        if(quality==0)return Note.square(url);
        int slash=url.indexOf('/',8),end=url.indexOf('/',slash+1);
        if(slash<0||end<0||!url.substring(slash+1,end).startsWith("orj"))return url;
        return url.substring(0,slash)+"/mw690"+url.substring(end);
    }
}

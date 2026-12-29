package app.mweiboberry;
import net.rim.device.api.ui.*;

class Banner extends Field {
    String title,sub;
    Banner(String a,String b){super(Field.NON_FOCUSABLE);title=a;sub=b;}
    protected void layout(int w,int h){setExtent(w,getFont().getHeight()+18);}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();
        g.setColor(0x182839);g.fillRect(0,0,w,h);
        g.setColor(0xff6746);g.fillRoundRect(12,9,8,h-18,6,6);
        g.setColor(0xffffff);g.drawText(title,32,8,DrawStyle.ELLIPSIS,w*3/5-32);
        g.setColor(0xc8d7e2);g.drawText(sub,w*3/5,8,DrawStyle.RIGHT|DrawStyle.ELLIPSIS,w*2/5-14);
    }
}
final class Tile extends Field {
    final Reader screen;final String title,text;final int action;final Note note;
    String arg="";
    Tile(Reader s,String a,String b,int cmd,Note n){
        super(Field.FOCUSABLE);screen=s;title=a;text=Note.clip(b.replace('\n',' '),110);action=cmd;note=n;
    }
    protected void layout(int w,int h){setExtent(w,2*getFont().getHeight()+24);}
    protected void drawFocus(Graphics g,boolean active){}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();boolean on=isFocus();
        g.setColor(on?0xffeee6:0xffffff);g.fillRect(0,0,w,h);
        g.setColor(0xdbe1e6);g.drawLine(14,h-1,w-12,h-1);
        if(on){g.setColor(0xe34621);g.fillRect(0,0,6,h);}
        Font f=getFont();g.setFont(f.derive(Font.BOLD));
        g.setColor(on?0xa22c11:0x192b3e);g.drawText(title,18,8,DrawStyle.ELLIPSIS,w-54);
        g.setFont(f);g.setColor(on?0x633725:0x496073);
        g.drawText(text,18,12+f.getHeight(),DrawStyle.ELLIPSIS,w-54);
        g.drawText("›",w-28,(h-f.getHeight())/2);
    }
    protected boolean navigationClick(int status,int time){screen.act(action,note,arg);return true;}
    protected boolean keyChar(char key,int status,int time){
        if(key=='\n'||key=='\r')return navigationClick(status,time);
        return super.keyChar(key,status,time);
    }
    protected boolean touchEvent(TouchEvent e){
        if(e.getEvent()==TouchEvent.CLICK&&e.getX(1)>=0&&e.getX(1)<getWidth()&&e.getY(1)>=0&&e.getY(1)<getHeight()){
            setFocus();return navigationClick(0,0);
        }
        return super.touchEvent(e);
    }
}

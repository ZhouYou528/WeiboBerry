package app.mweiboberry;
import net.rim.device.api.ui.*;

class Banner extends Field {
    String title,sub;
    int unread;
    Reader home;
    protected boolean touchEvent(TouchEvent e){
        if(home!=null&&e.getEvent()==TouchEvent.CLICK&&e.getX(1)>=0&&e.getX(1)<getWidth()&&e.getY(1)>=0&&e.getY(1)<getHeight()){
            if(home.ready)home.top();
            return true;
        }
        return super.touchEvent(e);
    }
    Banner(String a,String b){super(Field.NON_FOCUSABLE);title=a;sub=b;}
    void badge(int n){if(n!=unread){unread=n;invalidate();}}
    protected void layout(int w,int h){setExtent(w,46);}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();
        Look.gradient(g,w,h,Look.night?0x24455f:0x5199c9,Look.night?0x102336:0x155787);
        g.setColor(0x8fc3df);g.drawLine(0,0,w,0);
        g.setColor(0x0c416d);g.drawLine(0,h-1,w,h-1);
        g.setColor(0xd8620e);g.fillRoundRect(11,8,32,32,10,10);
        g.setColor(0xff902c);g.fillRoundRect(11,7,32,31,10,10);
        Font f=getFont().derive(Font.BOLD,23);g.setFont(f);
        g.setColor(0xffffff);g.drawText("微",11,(h-f.getHeight())/2,DrawStyle.HCENTER,32);
        int y=(h-f.getHeight())/2;
        g.setColor(0x0c4468);g.drawText(title,53,y+1,DrawStyle.ELLIPSIS,w*3/5-55);
        g.setColor(0xffffff);g.drawText(title,53,y,DrawStyle.ELLIPSIS,w*3/5-55);
        g.setFont(f.derive(Font.PLAIN,18));
        if(unread>0){
            int bw=Math.min(134,w*2/5-8);
            g.setColor(0xc83823);g.fillRoundRect(w-bw-9,9,bw,28,22,22);
            g.setColor(0xffffff);g.drawText(unread+" 条未读",w-bw-9,12,DrawStyle.HCENTER,bw);
        }else{
            g.setColor(0xe7f4ff);g.drawText(sub,w*3/5,12,DrawStyle.RIGHT|DrawStyle.ELLIPSIS,w*2/5-14);
        }
    }
}
final class Tile extends ImageRow {
    final Reader screen;final String title,text;final int action;final Note note;
    String arg="";
    Tile(Reader s,String a,String b,int cmd,Note n){
        super(Field.FOCUSABLE);screen=s;title=a;text=Note.clip(b.replace('\n',' '),110);action=cmd;note=n;
    }
    protected void layout(int w,int h){setExtent(w,action==Reader.FOLLOW?116:2*getFont().getHeight()+22);}
    protected void onFocus(int d){super.onFocus(d);invalidate();}
    protected void onUnfocus(){super.onUnfocus();invalidate();}
    protected void drawFocus(Graphics g,boolean active){}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();boolean on=isFocus();
        g.setColor(on?Look.selected():Look.paper());g.fillRect(0,0,w,h);
        g.setColor(Look.rule());g.drawLine(14,h-1,w-12,h-1);
        if(on){g.setColor(0x237ab0);g.fillRect(0,0,6,h);}
        int left=18;
        if(note!=null&&(action==Reader.AUTHOR||action==Reader.FOLLOW)){
            int side=Math.min((action==Reader.FOLLOW?78:h)-14,w>=480?54:40),y=((action==Reader.FOLLOW?78:h)-side)/2;
            net.rim.device.api.system.Bitmap b=Look.save?null:screen.shelf.thumbs.get(note.avatar,screen,side,this);
            if(b!=null)g.drawBitmap(12,y,side,side,b,0,0);
            else{
                g.setColor(0xaec5d4);g.fillRoundRect(12,y,side,side,6,6);g.setColor(0xffffff);
                g.drawText(title.length()==0?"微":title.substring(0,1),12,y+(side-getFont().getHeight())/2,DrawStyle.HCENTER,side);
            }
            left=24+side;
        }
        Font f=getFont();
        if(action==Reader.FOLLOW){
            g.setFont(f.derive(Font.BOLD,23));g.setColor(Look.link());
            g.drawText(title,left,10,DrawStyle.ELLIPSIS,w-left-135);
            boolean followed=Note.index(screen.shelf.following,note.uid,true)>=0;
            g.setColor(followed?0x557a91:0xea7722);g.fillRoundRect(w-122,8,110,32,9,9);
            g.setFont(f.derive(Font.PLAIN,18));g.setColor(0xffffff);
            g.drawText(followed?"已关注 F":"+ 关注 F",w-122,13,DrawStyle.HCENTER,110);
            g.setColor(Look.muted());g.drawText(note.bio.length()==0?"UID "+note.uid:note.bio,left,46,DrawStyle.ELLIPSIS,w-left-14);
            g.setColor(Look.inset());g.fillRect(0,78,w,36);g.setColor(Look.link());
            g.drawText(note.counts.length()==0?"公开微博":note.counts,6,85,DrawStyle.HCENTER|DrawStyle.ELLIPSIS,w-12);
            return;
        }
        g.setFont(f.derive(Font.BOLD));
        g.setColor(on?Look.link():Look.ink());g.drawText(title,left,8,DrawStyle.ELLIPSIS,w-left-36);
        g.setFont(f);g.setColor(Look.muted());
        g.drawText(text,left,12+f.getHeight(),DrawStyle.ELLIPSIS,w-left-36);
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

final class Tab extends Field {
    final Reader page;final String label;final int cmd;
    Tab(Reader p,String l,int c){super(Field.FOCUSABLE);page=p;label=l;cmd=c;}
    protected void layout(int w,int h){setExtent(Math.min(w,net.rim.device.api.system.Display.getWidth()/5),getFont().getHeight()+14);}
    protected void drawFocus(Graphics g,boolean on){}
    protected void onFocus(int d){super.onFocus(d);invalidate();}
    protected void onUnfocus(){super.onUnfocus();invalidate();}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();
        Look.gradient(g,w,h,isFocus()?0x398fc7:Look.paper(),isFocus()?0x166199:Look.night?0x20303e:0xd7e6f1);
        if(isFocus()){g.setColor(0xff9b32);g.fillRect(0,h-4,w,4);}
        g.setColor(Look.rule());g.drawLine(w-1,0,w-1,h);g.drawLine(0,h-1,w,h-1);
        int color=isFocus()?0xffffff:Look.link();
        g.setColor(color);
        g.setFont(getFont().derive(Font.PLAIN,19));
        int y=h/2,x=(w-g.getFont().getAdvance(label)-27)/2;
        if(w>=92){
            if(cmd==Reader.SEARCH){
                g.drawArc(x,y-10,14,14,0,360);g.drawArc(x+1,y-9,12,12,0,360);
                g.drawLine(x+12,y+2,x+19,y+9);g.drawLine(x+11,y+2,x+18,y+9);
            }else if(cmd==Reader.MINE){
                g.fillArc(x+5,y-10,10,10,0,360);
                g.fillRoundRect(x+1,y+1,18,8,8,8);
            }else if(cmd==Reader.SQUARE){
                g.fillRoundRect(x+3,y-10,14,19,3,3);
                g.setColor(isFocus()?0x2576aa:Look.inset());
                g.drawLine(x+6,y-5,x+14,y-5);g.drawLine(x+6,y-1,x+14,y-1);g.setColor(color);
            }else if(cmd==Reader.REFRESH){
                g.drawArc(x+1,y-9,18,18,55,296);g.drawArc(x+2,y-8,16,16,55,296);
                g.drawLine(x+10,y-4,x+17,y-6);g.drawLine(x+17,y-6,x+15,y-12);
            }else{
                for(int i=0;i<3;i++){
                    int yy=y-7+i*7;
                    g.drawLine(x,yy,x+18,yy);g.fillRect(x+(i==1?10:4),yy-2,4,5);
                }
            }
            g.drawText(label,x+26,(h-g.getFont().getHeight())/2);
        }else g.drawText(label,0,(h-g.getFont().getHeight())/2,DrawStyle.HCENTER,w);

    }
    protected boolean navigationClick(int s,int t){page.act(cmd,null,"");return true;}
    protected boolean keyChar(char k,int s,int t){return k=='\n'||k=='\r'?navigationClick(s,t):super.keyChar(k,s,t);}
    protected boolean touchEvent(TouchEvent e){
        if(e.getEvent()==TouchEvent.CLICK&&e.getX(1)>=0&&e.getX(1)<getWidth()&&e.getY(1)>=0&&e.getY(1)<getHeight())return navigationClick(0,0);
        return super.touchEvent(e);
    }
}

final class Waiting extends Field {
    Waiting(){super(Field.NON_FOCUSABLE);}
    protected void layout(int w,int h){setExtent(w,224);}
    protected void paint(Graphics g){
        int w=getWidth();
        for(int y=0;y<224;y+=112){
            g.setColor(Look.rule());g.fillRoundRect(12,y+14,52,52,6,6);
            g.fillRoundRect(78,y+16,w/4,15,5,5);
            g.setColor(Look.inset());g.fillRoundRect(78,y+46,w-100,13,5,5);
            g.fillRoundRect(78,y+72,w/2,13,5,5);g.drawLine(0,y+111,w,y+111);
        }
    }
}

/** Compact native list row. Preserve Weibo's rank rather than numbering ads. */
final class TrendRow extends Field {
    private final Reader screen;
    private final Note entry;
    TrendRow(Reader owner,Note n){super(Field.FOCUSABLE);screen=owner;entry=n;}
    protected void layout(int w,int h){setExtent(w,Look.height()+22);}
    protected void onFocus(int d){super.onFocus(d);invalidate();}
    protected void onUnfocus(){super.onUnfocus();invalidate();}
    protected void drawFocus(Graphics g,boolean active){}
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();
        g.setColor(isFocus()?Look.selected():Look.paper());g.fillRect(0,0,w,h);
        g.setColor(Look.rule());g.drawLine(46,h-1,w,h-1);
        if(isFocus()){g.setColor(0x3389bf);g.fillRect(0,0,4,h);}
        boolean hot="1".equals(entry.id)||"2".equals(entry.id)||"3".equals(entry.id);
        g.setColor(hot?0xe35826:Look.inset());g.fillRoundRect(11,(h-28)/2,31,28,7,7);
        g.setColor(hot?0xffffff:Look.muted());g.setFont(getFont().derive(Font.BOLD,17));
        g.drawText(entry.id,11,(h-g.getFont().getHeight())/2,DrawStyle.HCENTER,31);
        Font small=getFont().derive(Font.PLAIN,16);g.setFont(small);
        int tail=w<400?0:Math.min(w/4,small.getAdvance(entry.stats)+12);
        g.setColor(Look.muted());
        if(tail>0)g.drawText(entry.stats,w-tail-10,(h-small.getHeight())/2,DrawStyle.RIGHT|DrawStyle.ELLIPSIS,tail);
        g.setColor(Look.ink());g.setFont(getFont().derive(Font.PLAIN,Look.height()));
        g.drawText(entry.name,53,(h-g.getFont().getHeight())/2,DrawStyle.ELLIPSIS,w-66-tail);
    }
    protected boolean navigationClick(int status,int time){
        String s=entry.name;
        screen.act(Reader.TOPIC,entry,s.startsWith("#")?s:"#"+s+"#");return true;
    }
    protected boolean keyChar(char c,int flags,int time){
        if(c=='\n'||c=='\r')return navigationClick(flags,time);
        return super.keyChar(c,flags,time);
    }
    protected boolean touchEvent(TouchEvent e){
        if(e.getEvent()==TouchEvent.CLICK&&e.getX(1)>=0&&e.getX(1)<getWidth()&&e.getY(1)>=0&&e.getY(1)<getHeight()){
            setFocus();return navigationClick(0,0);
        }
        return super.touchEvent(e);
    }
}

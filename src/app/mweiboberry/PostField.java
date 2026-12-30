package app.mweiboberry;

import net.rim.device.api.system.Bitmap;
import net.rim.device.api.ui.*;

/** Classic full-width feed, with an avatar gutter and an inline grid of photos. */
final class PostField extends ImageRow {
    final Reader owner;
    final Note post;
    private final String[] lines=new String[5],urls=new String[9];
    private int lastWidth,lastHeight,count,pics,total,left,photoTop,side,face,cols,quote;
    private Font body,small,bold;
    PostField(Reader screen,Note note){
        super(Field.FOCUSABLE);owner=screen;post=note;
        total=post.photos();
        for(int i=0;i<total;i++)urls[i]=Note.square(note.picture(i));
    }
    private void wrap(String text,int width,int limit){
        int i=0;
        text=text.replace('\n',' ').trim();
        while(i<text.length()&&count<limit){
            int start=i,x=0;
            while(i<text.length()){
                char c=text.charAt(i);x+=body.getAdvance(c);
                if(x>width-10&&i>start)break;
                i++;
            }
            if(i<text.length()&&i>start+1&&text.charAt(i-1)>=0xd800&&text.charAt(i-1)<=0xdbff)i--;
            lines[count++]=text.substring(start,i);
            if(count==limit&&i<text.length())lines[count-1]+="…";
        }
    }
    protected void layout(int w,int available){
        int h=Look.height();
        if(lastWidth==w&&lastHeight==h&&getHeight()>0){setExtent(w,getHeight());return;}
        lastWidth=w;lastHeight=h;
        body=getFont().derive(Font.PLAIN,h);small=getFont().derive(Font.PLAIN,Math.max(16,h-4));
        bold=getFont().derive(Font.BOLD,h);
        face=w>=480?54:40;left=face+24;
        pics=Look.save?0:total;cols=pics==4?2:Math.max(1,Math.min(3,pics));
        int rows=(pics+cols-1)/cols;
        side=Math.min(rows==3?53:rows==2?65:80,(w-left-28)/cols);
        count=0;quote=-1;
        int split=post.body.indexOf("\n\n转发 ");
        if(split<0)wrap(post.body,w-left-14,rows>=3?3:4);
        else{
            wrap(post.body.substring(0,split),w-left-14,rows>=3?1:2);
            quote=count;wrap(post.body.substring(split+5),w-left-34,quote+2);
        }
        photoTop=15+bold.getHeight()+count*(body.getHeight()+Look.gap())+(quote>=0?18:0);
        setExtent(w,Math.max(face+22,photoTop+rows*(side+5)+small.getHeight()+13));
    }
    protected void drawFocus(Graphics g,boolean on){}
    protected void onFocus(int dir){
        super.onFocus(dir);invalidate();
        if(Look.save||owner.hidden||getManager()==null)return;
        int i=getIndex()+1;
        if(i>=owner.getFieldCount()||!(owner.getField(i) instanceof PostField))return;
        PostField next=(PostField)owner.getField(i);
        owner.shelf.thumbs.warm(next.post.avatar,owner,next.face);
        if(next.pics>0)owner.shelf.thumbs.warm(next.urls[0],owner,next.side);
    }
    protected void onUnfocus(){super.onUnfocus();invalidate();}
    private void text(Graphics g,String s,int x,int y,int width,int color){
        int i=0;
        while(i<s.length()){
            int a=s.indexOf('@',i),b=s.indexOf('#',i),at=a<0?b:b<0?a:Math.min(a,b);
            if(at<0)at=s.length();
            String part=s.substring(i,at);
            g.setColor(color);g.drawText(part,x,y,DrawStyle.ELLIPSIS,width);
            int step=body.getAdvance(part);x+=step;width-=step;
            if(at==s.length()||width<=0)break;
            int end=at+1;
            if(s.charAt(at)=='#'){
                int j=s.indexOf('#',end);end=j<0?s.length():j+1;
            }else while(end<s.length()&&" ，。！？：、/:#@".indexOf(s.charAt(end))<0)end++;
            part=s.substring(at,end);
            g.setColor(Look.link());g.drawText(part,x,y,DrawStyle.ELLIPSIS,width);
            step=body.getAdvance(part);x+=step;width-=step;
            if(width<=0)break;
            i=end;
        }
    }
    protected void paint(Graphics g){
        int w=getWidth(),h=getHeight();boolean focus=isFocus();
        g.setColor(focus?Look.selected():Look.paper());g.fillRect(0,0,w,h);
        g.setColor(Look.rule());g.drawLine(0,h-1,w,h-1);
        if(focus){g.setColor(0x2883bd);g.fillRect(0,0,4,h);}
        g.setColor(0x87a9bf);g.fillRoundRect(10,10,face+4,face+4,7,7);
        Bitmap avatar=Look.save?null:owner.shelf.thumbs.get(post.avatar,owner,face,this);
        if(avatar!=null)g.drawBitmap(12,12,face,face,avatar,0,0);
        else{
            g.setFont(bold);g.setColor(0xffffff);
            g.drawText(post.name.length()==0?"微":post.name.substring(0,1),12,12+(face-bold.getHeight())/2,DrawStyle.HCENTER,face);
        }
        int tw=Math.min(w/3,small.getAdvance(post.when)+6);
        g.setFont(bold);g.setColor(Look.link());
        g.drawText(post.name,left,8,DrawStyle.ELLIPSIS,w-left-tw-16);
        g.setFont(small);g.setColor(Look.muted());
        g.drawText(post.when,w-tw-12,11,DrawStyle.RIGHT|DrawStyle.ELLIPSIS,tw);
        g.setFont(body);
        int y=12+bold.getHeight(),lh=body.getHeight()+Look.gap();
        for(int i=0;i<count;i++){
            if(i==quote){
                g.setColor(Look.inset());g.fillRoundRect(left,y+3,w-left-12,(count-i)*lh+11,8,8);
                g.setColor(Look.rule());g.drawRoundRect(left,y+3,w-left-12,(count-i)*lh+11,8,8);
                y+=9;
            }
            boolean quoted=quote>=0&&i>=quote;
            text(g,lines[i],left+(quoted?9:0),y,w-left-(quoted?30:12),quoted?Look.muted():Look.ink());
            y+=lh;
        }
        for(int i=0;i<pics;i++){
            int x=left+i%cols*(side+5),top=photoTop+i/cols*(side+5);
            g.setColor(Look.rule());g.drawRect(x-1,top-1,side+2,side+2);
            Bitmap b=owner.shelf.thumbs.get(urls[i],owner,side,this);
            if(b!=null)g.drawBitmap(x,top,side,side,b,0,0);
            else{
                g.setColor(Look.inset());g.fillRect(x,top,side,side);
                g.setFont(small);g.setColor(Look.muted());g.drawText(""+(i+1),x,top+(side-small.getHeight())/2,DrawStyle.HCENTER,side);
            }
        }
        g.setFont(small);g.setColor(Look.muted());
        g.drawText((Look.save&&total>0?"[图 "+total+"]   ":"")+post.stats,left,h-7-small.getHeight(),DrawStyle.ELLIPSIS,w-left-10);
    }
    void author(){
        Note n=owner.person(post);
        owner.act(Reader.AUTHOR,n,"");
    }
    protected boolean navigationClick(int status,int time){owner.act(Reader.OPEN,post,"");return true;}
    protected boolean keyChar(char k,int status,int time){
        if(k=='\n'||k=='\r')return navigationClick(status,time);
        if(Character.toLowerCase(k)=='a'&&Note.digits(post.uid)){author();return true;}
        if(Character.toLowerCase(k)=='p'&&total>0){owner.act(Reader.PHOTO,post,post.picture(0));return true;}
        return super.keyChar(k,status,time);
    }
    protected boolean touchEvent(TouchEvent e){
        int x=e.getX(1),y=e.getY(1);
        if(e.getEvent()!=TouchEvent.CLICK||x<0||y<0||x>=getWidth()||y>=getHeight())return super.touchEvent(e);
        setFocus();
        if(x<left&&y<face+22&&Note.digits(post.uid)){author();return true;}
        if(y>=photoTop&&x>=left&&x<left+cols*(side+5)){
            int i=(y-photoTop)/(side+5)*cols+(x-left)/(side+5);
            if(i<pics){owner.act(Reader.PHOTO,post,post.picture(i));return true;}
        }
        return navigationClick(0,0);
    }
}

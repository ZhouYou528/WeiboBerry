package app.mweiboberry;

import java.util.Vector;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.component.*;
import net.rim.device.api.ui.container.*;
import net.rim.device.api.system.Display;
import net.rim.device.api.system.EncodedImage;

final class Reader extends MainScreen {
    static final int HOME=0,SEARCH=1,AUTHOR=2,DETAIL=3,COMMENTS=4,PHOTO=5,LIST=6,SAVED=7,STREAM=8,START=9;
    static final int OPEN=11,GO=12,FOLLOW=13,STAR=14,UPDATE=15,REFRESH=16;
    final Starter app;
    final Shelf shelf;
    final int page;
    final Note subject;
    String query="";
    EditField input;
    LabelField status=new LabelField("");
    volatile Work worker;
    boolean closed;
    Reader(Starter owner){this(owner,new Shelf(),START,null,"");}
    Reader(Starter owner,Shelf store,int mode,Note selected,String arg){
        app=owner;shelf=store;page=mode;subject=selected;query=arg;
        String[] titles={"首页","搜索博主","博主主页","微博正文","评论","配图","本地关注","收藏","订阅动态","WeiboBerry"};
        setTitle(new Banner(mode==START?"WeiboBerry":titles[mode],mode==AUTHOR?selected.name:"游客阅读"));
        setStatus(status);
        if(mode==START)home();
        else if(mode==SEARCH){
            input=new EditField("昵称或 UID  ","",48,Field.USE_ALL_WIDTH);
            add(input);row("搜索","输入后按回车",GO,null);hint("搜索公开博主");
        }else if(mode==DETAIL)detail();
        else if(mode==LIST||mode==SAVED)library();
        else load();
    }
    void hint(String s){status.setText(s);}
    void home(){
        deleteAll();
        row("搜索博主","S    输入昵称或数字 UID",SEARCH,null);
        row("订阅动态","R    刷新本地关注的博主",STREAM,null);
        row("我的关注","F    本地订阅",LIST,null);
        row("离线收藏","B    查看已保存的正文",SAVED,null);
        row("人民日报","浏览公开微博",AUTHOR,new Note("2803301701","人民日报"));
        row("新京报","浏览公开微博",AUTHOR,new Note("1644114654","新京报"));
        row("检查更新","U    WeiboBerry "+Starter.VERSION,UPDATE,null);
        load();
    }
    void library(){
        deleteAll();
        Vector v=page==LIST?shelf.following:shelf.saved;
        showItems(v,page==LIST);
        if(v.size()==0)row("搜索博主",page==LIST?"在博主主页按 F 关注":"在微博正文按 B 收藏",SEARCH,null);
        hint("共 "+v.size()+" 项    Back 返回");
    }
    void row(String title,String text,int action,Note n){add(new Tile(this,title,text,action,n));}
    void detail(){
        deleteAll();Note n=subject;
        add(new Banner(n.name,n.when));
        add(new RichTextField(n.body,Field.READONLY|Field.FOCUSABLE));
        add(new LabelField(n.stats));
        row("查看评论","C    第一页公开评论",COMMENTS,n);
        String urls=n.photo;int count=0;
        while(urls.indexOf('\n')>0){
            int end=urls.indexOf('\n');String u=urls.substring(0,end);
            Tile t=new Tile(this,"配图 "+(++count),"按需加载",PHOTO,n);t.arg=u;add(t);
            urls=urls.substring(end+1);
        }
        row(Note.index(shelf.saved,n.id,false)<0?"收藏正文":"取消收藏","B    保存在本机",STAR,n);
        if(Note.digits(n.uid))row(n.name,"进入博主主页",AUTHOR,new Note(n.uid,n.name));
        hint("C 评论    B 收藏    Back 返回");
    }
    void showItems(Vector v,boolean people){
        for(int i=0;i<v.size();i++){
            Note n=(Note)v.elementAt(i);
            row(people?n.name:n.name+"   "+n.when+(n.photo.length()>0?"  [图]":""),people&&n.body.length()==0?"UID "+n.uid:n.body,people?AUTHOR:OPEN,n);
        }
    }
    void paintData(Vector v){
        if(page==START){hint(shelf.error.length()>0?shelf.error:"S 搜索    R 动态    U 更新");return;}
        if(page==STREAM) v=timeline();
        if(page==SEARCH){while(getFieldCount()>2)delete(getField(2));}
        else deleteAll();
        if(page==AUTHOR)row(subject.name,Note.index(shelf.following,subject.uid,true)<0?"F  + 本地关注":"F  已关注 · 点击取消",FOLLOW,subject);
        if(page==COMMENTS){
            for(int i=0;i<v.size();i++){
                Note n=(Note)v.elementAt(i);
                add(new Banner(n.name,n.when));add(new RichTextField(n.body,Field.READONLY|Field.FOCUSABLE));
            }
        }else showItems(v,page==SEARCH);
        if(page==SEARCH&&getFieldCount()>2)getField(2).setFocus();
        if(v.isEmpty())row("暂无内容",page==STREAM&&shelf.following.isEmpty()?"先搜索并关注博主":"点击重试",page==STREAM&&shelf.following.isEmpty()?SEARCH:REFRESH,null);
        hint("共 "+v.size()+" 条    R 刷新    Back 返回");
    }
    Vector timeline(){
        Vector v=new Vector();
        for(int i=0;i<shelf.recent.size();i++){
            Note n=(Note)shelf.recent.elementAt(i);
            if(Note.index(shelf.following,n.uid,true)>=0)v.addElement(n);
        }
        return v;
    }
    void toggle(final Vector v,Note n,boolean user){
        int index=Note.index(v,user?n.uid:n.id,user);
        if(index<0&&v.size()>=(user?12:40)){hint("已达本地上限，请先移除一项");return;}
        if(index>=0)v.removeElementAt(index);else v.insertElementAt(n,0);
        if(user){
            delete(getField(0));insert(new Tile(this,n.name,index<0?"F  已关注 · 点击取消":"F  + 本地关注",FOLLOW,n),0);
            getField(0).setFocus();
        }else detail();
        hint(index<0?"已添加":"已移除");
        new Thread(new Runnable(){public void run(){
            shelf.store();
            if(shelf.error.length()>0)app.invokeLater(new Runnable(){public void run(){if(!closed)hint(shelf.error);}});
        }}).start();
    }
    void act(int action,Note n,String value){
        if(page==START&&worker!=null)return;
        if(action==GO){query=input.getText().trim();if(query.length()==0){hint("请先输入昵称或 UID");return;}load();return;}
        if(action==REFRESH){load();return;}
        if(action==FOLLOW||action==STAR){toggle(action==STAR?shelf.saved:shelf.following,n,action==FOLLOW);return;}
        if(action==UPDATE){app.pushScreen(new Updates(app));return;}
        app.pushScreen(new Reader(app,shelf,action==OPEN?DETAIL:action,n,value));
    }
    protected boolean keyChar(char k,int flags,int time){
        if(input!=null&&input.isFocus()){
            if(k=='\n'||k=='\r'){act(GO,null,"");return true;}
            return super.keyChar(k,flags,time);
        }
        char c=Character.toLowerCase(k);
        if(c=='u')act(UPDATE,null,"");
        else if(c=='s'&&page!=SEARCH)act(SEARCH,null,"");
        else if(page==START&&c=='f')act(LIST,null,"");
        else if(page==START&&c=='b')act(SAVED,null,"");
        else if(page==START&&c=='r')act(STREAM,null,"");
        else if(page==DETAIL&&c=='c')act(COMMENTS,subject,"");
        else if(page==DETAIL&&c=='b')act(STAR,subject,"");
        else if(page==AUTHOR&&c=='f'&&getFieldCount()>0)act(FOLLOW,subject,"");
        else if(c=='r'&&(page==STREAM||page==AUTHOR||page==COMMENTS||page==PHOTO||page==SEARCH))load();
        else return super.keyChar(k,flags,time);
        return true;
    }
    public boolean onClose(){
        closed=true;Work w=worker;worker=null;if(w!=null)w.web.stop();
        return super.onClose();
    }
    public boolean isDirty(){return false;}
    protected void onExposed(){
        super.onExposed();
        if(page==LIST||page==SAVED)library();
    }
    void load(){
        if(worker!=null)return;
        if(page==STREAM)paintData(new Vector());
        if(page==STREAM&&shelf.following.isEmpty())return;
        hint(page==START?"正在读取本地记录…":"正在加载…   Back 取消");
        worker=new Work();new Thread(worker).start();
    }
    final class Work implements Runnable {
        final Web web=new Web();
        final String term=query;
        Vector result=new Vector();
        String failure="";
        net.rim.device.api.system.Bitmap image;
        public void run(){
            try{
                if(page==START)shelf.read();
                if(page==SEARCH)result=web.load(Note.digits(term)?Note.PROFILE:Note.SEARCH,term);
                if(page==AUTHOR)result=web.load(Note.POSTS,subject.uid);
                if(page==COMMENTS)result=web.load(Note.COMMENTS,subject.id);
                if(page==PHOTO){
                    byte[] b=web.photo(term);
                    EncodedImage e=EncodedImage.createEncodedImage(b,0,b.length);
                    if(e==null||e.getWidth()<=0||e.getHeight()<=0||(long)e.getWidth()*e.getHeight()>4000000L)throw new java.io.IOException("无法显示该图片");
                    int factor=Math.max(1,(e.getWidth()+Display.getWidth()-1)/Display.getWidth());
                    image=e.scaleImage32(factor<<16,factor<<16).getBitmap();
                }
                if(page==STREAM){
                    Object[] group=new Object[shelf.following.size()];shelf.following.copyInto(group);
                    for(int j=0;j<group.length;j++){
                        web.check();Vector posts=web.load(Note.POSTS,((Note)group[j]).uid);
                        for(int i=0;i<posts.size();i++)Note.insert(result,(Note)posts.elementAt(i));
                    }
                }
            }catch(Throwable e){failure=Note.clip(e.getMessage()==null?"数据处理失败":e.getMessage(),36);}
            app.invokeLater(new Runnable(){public void run(){
                if(worker!=Work.this||closed)return;worker=null;
                if(page==STREAM&&result.size()>0){
                    for(int i=0;i<result.size();i++)Note.insert(shelf.recent,(Note)result.elementAt(i));
                    new Thread(new Runnable(){public void run(){shelf.store();}}).start();
                }
                if(page==PHOTO&&image!=null){deleteAll();add(new BitmapField(image));hint("Back 返回");}
                else if(page!=PHOTO&&(failure.length()==0||page==STREAM))paintData(result);
                if(failure.length()>0){
                    if(getFieldCount()==0)row("重新加载","请检查 Wi-Fi 和日期",REFRESH,null);
                    hint("R 重试   "+failure);
                }
            }});
        }
    }
}

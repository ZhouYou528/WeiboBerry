package app.mweiboberry;

import java.util.Vector;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.component.*;
import net.rim.device.api.ui.container.*;



final class Reader extends MainScreen {
    static final int HOME=0,SEARCH=1,AUTHOR=2,DETAIL=3,COMMENTS=4,PHOTO=5,LIST=6,SAVED=7,START=9;
    static final int OPEN=11,GO=12,FOLLOW=13,STAR=14,UPDATE=15,REFRESH=16;
    static final int SETTINGS=17,SIZE=18,QUALITY=19,DATA=20,DARK=21,TOPIC=22,NEXT=23,PREV=24,HOT=25;
    static final int SQUARE=26,POPULAR=27,MINE=28,FIND=29,LOCAL=30,HISTORY=31,CLEAR=32,
        GROUPS=33,GROUP=34,ASSIGN=35,PICK=36,MORE=37,SPACE=38,ARCHIVE=39,OFFPOST=40,MANUAL=41,COPY=42;
    Vector posts=new Vector();
    int visible=20;
    boolean adding,ended,offline;
    String cursor="";
    String caption(){
        switch(page){
            case SQUARE:return "广场";
            case POPULAR:return "热门微博";
            case MINE:return "我的";
            case GROUPS:return "关注分组";
            case GROUP:return Shelf.labels[Integer.parseInt(query)];
            case ASSIGN:return "设置分组";
            case LOCAL:return "本机搜索";
            case ARCHIVE:return "离线阅读";
            case SEARCH:return "搜索";
            case SETTINGS:return "阅读设置";
            case TOPIC:return "微博搜索";
            case HOT:return "热门评论";
            case START:return "WeiboBerry";
            case AUTHOR:return "博主主页";
            case DETAIL:return "微博正文";
            case COMMENTS:return "评论";
            case LIST:return "我的关注";
            case SAVED:return "我的收藏";
            default:return "WeiboBerry";
        }
    }
    boolean paged(){return page==POPULAR||page==TOPIC||page==AUTHOR;}
    void link(String label,String desc,int cmd,Note n,String term){
        Tile t=new Tile(this,label,desc,cmd,n);t.arg=term;add(t);
    }
    void mine(){
        deleteAll();
        row("我的关注   "+shelf.following.size(),"F    查看和管理本机关注",LIST,null);
        row("关注分组","按分组查看已缓存的微博",GROUPS,null);
        row("我的收藏   "+shelf.saved.size(),"B    打开已保存的正文",SAVED,null);
        row("离线阅读","仅查看本机动态、收藏和已缓存的图片",ARCHIVE,null);
        row("检查更新","WeiboBerry  "+Starter.VERSION,UPDATE,null);
        hint("本机游客资料    Back 返回");
    }
    void groups(){
        deleteAll();
        for(int i=0;i<Shelf.labels.length;i++){
            int count=0;
            for(int j=0;j<shelf.following.size();j++)
                if(shelf.group(((Note)shelf.following.elementAt(j)).uid)==i)count++;
            boolean pick=page==ASSIGN;
            String desc=pick?subject.name+"  "+(shelf.group(subject.uid)==i?"当前分组":"移入此组"):count+" 位博主";
            link(Shelf.labels[i],desc,pick?PICK:GROUP,subject,""+i);
        }
        hint("博主主页按 G 分组    Back 返回");
    }
    void local(){
        deleteAll();
        int group=page==GROUP?Integer.parseInt(query):-1;
        Vector all=shelf.local(page==LOCAL?query:"",group,page!=GROUP);
        if(group>=0){
            for(int i=0;i<shelf.following.size();i++){
                Note n=(Note)shelf.following.elementAt(i);
                if(shelf.group(n.uid)==group)row(n.name,"打开主页 · 按 G 更改分组",AUTHOR,n);
            }
        }
        showItems(all,false);
        if(getFieldCount()==0)row("暂无内容",group>=0?"关注博主后在主页按 G 分组":"返回上一页",HOME,null);
        hint(all.size()+" 条本机微博    Back 返回");
    }
    void searchTools(){
        while(getFieldCount()>1)delete(getField(getFieldCount()-1));
        row("搜索微博","关键词或 #话题#    回车",FIND,null);
        row("搜索博主","昵称或数字 UID",GO,null);
        row("搜索本机","查找已缓存的动态和收藏",LOCAL,null);
        for(int i=0;i<shelf.history.size();i++){
            String term=(String)shelf.history.elementAt(i);
            link(term,"最近搜索 · 点选后修改或搜索",HISTORY,null,term);
        }
        if(!shelf.history.isEmpty())row("清空搜索历史","仅清除本机搜索词",CLEAR,null);
        hint("回车搜微博    选择搜索博主可找人");
    }
    void square(Vector list){
        deleteAll();
        row("热门微博","浏览公开推荐    H",POPULAR,null);
        row("实时热搜榜","按 R 刷新 · 选择热搜查看相关微博",REFRESH,null);
        for(int i=0;i<list.size();i++)add(new TrendRow(this,(Note)list.elementAt(i)));
        hint("热搜 "+list.size()+" 条   H 热门   R 刷新");
    }
    void showPage(Vector batch){
        int before=posts.size();
        if(adding){
            Vector next=Note.append(posts,batch);
            if(next.size()==before){
                endPages();hint("没有更多公开微博");return;
            }
            posts=next;number=target;
        }else{
            if(batch.isEmpty()&&!posts.isEmpty()){hint("暂无新内容，保留列表");return;}
            posts=batch;number=1;ended=false;
        }
        cursor=batch.isEmpty()?"":((Note)batch.firstElement()).cursor;
        if(posts.size()>=60||"0".equals(cursor))ended=true;
        paintData(posts);
        int base=page==AUTHOR?1:0;
        if(adding&&posts.size()>before)getField(base+before).setFocus();
        if(!ended&&!posts.isEmpty())row("加载更多","N    继续阅读公开微博",MORE,null);
        if(page==AUTHOR&&Note.index(shelf.following,subject.uid,true)>=0)
            row("设置关注分组","G    "+Shelf.labels[shelf.group(subject.uid)],ASSIGN,subject);
        if(!posts.isEmpty())hint(posts.size()+" 条    "+(ended?"":"N 更多    ")+(page==AUTHOR?"G 分组    ":"")+"R 刷新");
    }
    void endPages(){
        ended=true;
        for(int i=getFieldCount()-1;i>=0;i--){
            Field f=getField(i);
            if(f instanceof Tile&&((Tile)f).action==MORE)delete(f);
        }
    }
    void more(){
        if(worker!=null)return;
        if(page==START){
            if(visible>=timeline().size()){hint("已到本机列表末尾");return;}
            int old=visible;visible+=20;paintData(null);getField(old+1).setFocus();return;
        }
        if(ended||posts.isEmpty()){hint("暂无更多公开微博");return;}
        adding=true;target=number+1;load();
    }
    Banner banner;
    String expanded;
    int lastPage=1;
    int number=1,target=1,theme;
    final Starter app;
    final Shelf shelf;
    final int page;
    final Note subject;
    String query="";
    EditField input;
    LabelField status=new LabelField("",Field.USE_ALL_WIDTH){
        protected void paint(Graphics g){
            g.setColor(Look.inset());g.fillRect(0,0,getWidth(),getHeight());g.setColor(Look.muted());super.paint(g);
        }
    };
    volatile Work worker;
    volatile boolean closed,hidden;
    boolean ready;
    int seen;
    Waiting waiting;
    Reader(Starter owner){this(owner,new Shelf(),START,null,"");}
    Reader(Starter owner,Shelf store,int mode,Note selected,String arg){
        app=owner;shelf=store;page=mode==OFFPOST?DETAIL:mode;subject=selected;query=arg;
        offline=mode==ARCHIVE||mode==LOCAL||mode==OFFPOST;
        banner=new Banner(caption(),mode==AUTHOR?selected.name:mode==START?"我的首页":mode==TOPIC||mode==LOCAL?arg:offline?"本机内容":"游客阅读");
        if(mode==START)banner.home=this;
        setTitle(banner);setStatus(status);style();theme=shelf.theme;
        if(mode==START)load();
        else if(mode==SETTINGS)settings();
        else if(mode==SQUARE){square(shelf.ranks);if(shelf.ranks.isEmpty()||System.currentTimeMillis()-shelf.ranksTime>180000)load();}
        else if(mode==POPULAR&&!shelf.popular.isEmpty()){
            showPage(shelf.popular);
            if(System.currentTimeMillis()-shelf.popularTime>180000)load();
        }
        else if(mode==MINE)mine();
        else if(mode==GROUPS||mode==ASSIGN)groups();
        else if(mode==GROUP||mode==LOCAL||mode==ARCHIVE)local();
        else if(mode==SEARCH){
            input=new EditField("搜索  ","",48,Field.USE_ALL_WIDTH);
            input.setBackground(net.rim.device.api.ui.decor.BackgroundFactory.createSolidBackground(0xffffff));
            if(arg.length()>0)input.setText(arg);
            add(input);searchTools();if(arg.length()>0)load();
        }else if(page==DETAIL){detail();if(!offline&&selected.truncated()&&!Look.save)load();}
        else if(mode==LIST||mode==SAVED)library();
        else if(mode==AUTHOR){
            Vector posts=shelf.cached(selected.uid);
            showPage(posts);
            if(!shelf.fresh(selected.uid))load();
        }else load();
    }
    void hint(String s){status.setText(s);}
    void bar(){
        HorizontalFieldManager nav=new HorizontalFieldManager();
        nav.add(new Tab(this,"首页",REFRESH));nav.add(new Tab(this,"广场",SQUARE));
        nav.add(new Tab(this,"搜索",SEARCH));nav.add(new Tab(this,"我的",MINE));
        nav.add(new Tab(this,"设置",SETTINGS));add(nav);
    }
    void library(){
        deleteAll();
        Vector v=page==LIST?shelf.following:shelf.saved;
        showItems(v,page==LIST);
        if(v.size()==0)row("搜索博主",page==LIST?"在博主主页按 F 关注":"在微博正文按 B 收藏",SEARCH,null);
        hint("共 "+v.size()+" 项    Back 返回");
    }
    void row(String title,String text,int action,Note n){add(new Tile(this,title,text,action,n));}
    void style(){
        getMainManager().setBackground(net.rim.device.api.ui.decor.BackgroundFactory.createSolidBackground(Look.paper()));
        status.setFont(getFont().derive(Font.PLAIN,18));
    }
    void settings(){
        deleteAll();style();
        String[] sizes={"小","标准","大"},quality={"小图","标准","清晰"};
        row("阅读字号    "+sizes[Look.size],"切换时间线和正文的文字大小",SIZE,null);
        row("图片质量    "+quality[Look.quality],"查看图片时使用，清晰模式消耗更多流量",QUALITY,null);
        row("省流量    "+(Look.save?"开":"关"),"开启后隐藏头像和配图，按 P 仍可看图",DATA,null);
        row("夜间模式    "+(Look.night?"开":"关"),"切换浅色或深色阅读背景",DARK,null);
        String[] spacing={"紧凑","标准","宽松"};
        row("时间线行距    "+spacing[Look.spacing],"调整微博预览行距",SPACE,null);
        row("启动时刷新    "+(Look.manual?"关":"开"),"关闭后按 R 更新首页",MANUAL,null);
        row("检查更新","U    WeiboBerry "+Starter.VERSION,UPDATE,null);
        hint("点击或按中键切换    Back 返回");
    }
    void reading(String text,boolean quote){
        RichTextField f=new RichTextField(text,Field.READONLY|Field.FOCUSABLE){
            protected void paint(Graphics g){g.setColor(Look.ink());super.paint(g);}
        };
        f.setFont(getFont().derive(Font.PLAIN,Look.height()));
        f.setPadding(10,14,10,14);
        f.setBackground(net.rim.device.api.ui.decor.BackgroundFactory.createSolidBackground(quote?Look.inset():Look.paper()));
        add(f);
    }
    void detail(){
        deleteAll();Note n=subject;
        if(offline)add(new Banner(n.name,n.when));else if(Note.digits(n.uid))row(n.name,n.when+"    进入主页",AUTHOR,person(n));
        String body=expanded==null?n.body:expanded;
        int split=body.indexOf("\n\n转发 ");
        reading(split<0?body:body.substring(0,split),false);
        if(split>=0)reading(body.substring(split+2),true);
        if(Note.digits(n.id))row("复制原文链接","Y    m.weibo.cn/detail/"+n.id,COPY,n);
        if(offline){
            row(Note.index(shelf.saved,n.id,false)<0?"收藏正文":"取消收藏","B    保存在本机",STAR,n);
            hint("离线阅读   B 收藏   Back 返回");return;
        }
        if(n.truncated()&&expanded==null)row("展开全文","按 L 读取公开详情",REFRESH,null);
        if(n.photos()>0)row("查看配图  ("+n.photos()+")","P    左右切换 · 缩放 · 保存",PHOTO,n);
        row("查看评论",n.stats,COMMENTS,n);
        row("热门评论","H    查看热门评论和楼中楼",HOT,n);
        row(Note.index(shelf.saved,n.id,false)<0?"收藏正文":"取消收藏","B    保存在本机",STAR,n);
        Vector links=Note.links(body);
        for(int i=0;i<links.size();i++){
            String token=(String)links.elementAt(i);boolean tag=token.charAt(0)=='#';
            Tile t=new Tile(this,token,tag?"查看话题微博":"按昵称查找博主",tag?TOPIC:SEARCH,null);
            t.arg=tag?token:token.substring(1);add(t);
        }
        hint("C 评论   B 收藏   P 看图   Back 返回");
    }
    Note person(Note post){
        Note n=new Note(post.uid,post.name);n.avatar=post.avatar;n.bio=post.bio;n.counts=post.counts;return n;
    }
    void profile(Vector posts){
        for(int i=0;i<posts.size();i++){
            Note n=(Note)posts.elementAt(i);
            if(!subject.uid.equals(n.uid))continue;
            if(n.avatar.length()>0)subject.avatar=n.avatar;
            if(n.bio.length()>0)subject.bio=n.bio;
            if(n.counts.length()>0)subject.counts=n.counts;
            if(subject.counts.length()>0)break;
        }
        if(subject.bio.length()==0)subject.bio=subject.body;
        row(subject.name,"",FOLLOW,subject);
    }
    void badge(Vector v){
        int count=0;
        if(!shelf.initialized&&!v.isEmpty()){
            shelf.readId=((Note)v.firstElement()).id;shelf.initialized=true;
        }
        for(int i=0;i<v.size();i++)if(Note.newer(((Note)v.elementAt(i)).id,shelf.readId))count++;
        banner.badge(count);
    }
    void top(){
        Vector v=timeline();
        if(!v.isEmpty()&&getFieldCount()>1){
            String id=((Note)v.firstElement()).id;
            if(Note.newer(id,shelf.readId)){shelf.readId=id;persistFeed();}
            badge(v);getField(1).setFocus();getMainManager().setVerticalScroll(0);
            hint("已读到最新    R 刷新    O 设置");
        }
    }
    void showItems(Vector v,boolean people){
        for(int i=0;i<v.size();i++){
            Note n=(Note)v.elementAt(i);
            if(people)row(n.name,n.body.length()==0?"UID "+n.uid:n.body,AUTHOR,n);
            else add(new PostField(this,n));
        }
    }
    // Keep existing fields for unchanged posts. The bar occupies slot zero.
    void updateRows(Vector v){
        for(int i=getFieldCount()-1;i>=1;i--){
            Field row=getField(i);
            if(!(row instanceof PostField)||!v.contains(((PostField)row).post))delete(row);
        }
        for(int i=0;i<v.size();i++){
            Note post=(Note)v.elementAt(i);
            if(i+1==getFieldCount())add(new PostField(this,post));
            else if(((PostField)getField(i+1)).post!=post)insert(new PostField(this,post),i+1);
        }
    }
    void paintData(Vector v){
        String focus="";
        boolean initial=page==START&&(getFieldCount()<2||!(getField(1) instanceof PostField));
        for(int i=0;i<getFieldCount();i++){
            Field f=getField(i);
            if(f instanceof PostField&&f.isFocus()){focus=((PostField)f).post.id;break;}
        }
        if(page==START){
            seen=shelf.changes;v=timeline();badge(v);
            if(getFieldCount()==0)bar();
            int all=v.size();
            if(all>visible)v.setSize(visible);
            updateRows(v);
            if(all>visible)row("加载更多","N   还有 "+(all-visible)+" 条缓存微博",MORE,null);
            if(shelf.following.isEmpty()){
                row("去广场看看","实时热搜 · 热门微博",SQUARE,null);
                row("搜索微博和博主","按 S 搜索，进入博主主页按 F 关注",SEARCH,null);
                row("人民日报","浏览公开微博",AUTHOR,new Note("2803301701","人民日报"));
                row("新京报","浏览公开微博",AUTHOR,new Note("1644114654","新京报"));
                hint("关注后，微博会出现在这里");return;
            }
        }else if(page==SEARCH){while(getFieldCount()>4)delete(getField(4));}
        else deleteAll();
        if(page==AUTHOR)profile(v);
        if(page==COMMENTS||page==HOT){
            int max=number;
            if(number>1)row("上一页","P    第 "+(number-1)+" 页",PREV,null);
            for(int i=0;i<v.size();i++){
                Note n=(Note)v.elementAt(i);
                if(i==0)try{max=Math.max(number,Integer.parseInt(n.counts));}catch(Exception ignore){}
                if(Note.digits(n.uid))row(n.name,n.when+"    "+n.stats,AUTHOR,person(n));
                else add(new Banner(n.name,n.when));
                int thread=n.body.indexOf("\n    "),reply=n.body.indexOf("\n\n回复 ");
                if(reply>=0)thread=reply;
                reading(thread<0?n.body:n.body.substring(0,thread),false);
                if(thread>=0)reading(n.body.substring(thread).trim(),true);
            }
            if(page==HOT){if(!v.isEmpty()){hint("热门评论   R 刷新   Back 返回");return;}max=1;}
            if(max>number)row("下一页","N    第 "+(number+1)+" 页",NEXT,null);
            if(!v.isEmpty()){
                hint("第 "+number+" / "+max+" 页   P 上页   N 下页");
                lastPage=max;return;
            }
        }else if(page!=START)showItems(v,page==SEARCH);
        if(page==SEARCH&&getFieldCount()>4)getField(4).setFocus();
        if(v.isEmpty()){
            if(worker!=null)placeholder();
            else row("暂无内容","点击重试",REFRESH,null);
        }else if(page==START||page==AUTHOR){
            int pos=Note.index(v,focus,false);
            if(pos>=0)getField(pos+1).setFocus();
            else if(initial)getField(1).setFocus();
        }
        hint(page==START?"T 已读   R 刷新   N 更多   D 广场":"共 "+v.size()+" 条    R 刷新    Back 返回");
    }
    void placeholder(){
        waiting=new Waiting();add(waiting);
    }
    void clearWaiting(){
        if(waiting!=null&&waiting.getManager()!=null)delete(waiting);
        waiting=null;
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
            if(index>=0)shelf.assign(n.uid,0);
            shelf.changes++;if(index<0)shelf.merge(shelf.cached(n.uid));
            delete(getField(0));insert(new Tile(this,n.name,index<0?"F  已关注 · 点击取消":"F  + 本地关注",FOLLOW,n),0);
            Field last=getField(getFieldCount()-1);
            if(last instanceof Tile&&((Tile)last).action==ASSIGN)delete(last);
            if(index<0)row("设置关注分组","G    选择分组",ASSIGN,n);
            getField(0).setFocus();
        }else detail();
        hint(index<0?"已添加":"已移除");
        new Thread(new Runnable(){public void run(){
            shelf.store();
            if(shelf.error.length()>0)app.invokeLater(new Runnable(){public void run(){if(!closed)hint(shelf.error);}});
        }}).start();
    }
    void act(int action,Note n,String value){
        if(page==START&&!ready)return;
        if(action==HOME){onClose();return;}
        if(action==COPY&&n!=null&&Note.digits(n.id)){
            String url="https://m.weibo.cn/detail/"+n.id;
            try{net.rim.device.api.system.Clipboard.getClipboard().put(url);hint("已复制原文链接");}
            catch(Throwable e){hint(url);}
            return;
        }
        if(offline&&action==OPEN)action=OFFPOST;
        if(offline&&action!=OFFPOST&&action!=STAR){hint("离线阅读仅显示本机内容");return;}
        if(action==MORE){more();return;}
        if(action==MANUAL){Look.manual=!Look.manual;settings();getField(5).setFocus();persistFeed();return;}
        if(action==SPACE){Look.spacing=(Look.spacing+1)%3;shelf.theme++;settings();getField(4).setFocus();persistFeed();return;}
        if(action==ASSIGN&&Note.index(shelf.following,n.uid,true)<0){hint("先按 F 关注博主");return;}
        if(action==PICK){shelf.assign(subject.uid,Integer.parseInt(value));persistFeed();onClose();return;}
        if(action==HISTORY){input.setText(value);input.setFocus();return;}
        if(action==CLEAR){shelf.history.removeAllElements();persistFeed();searchTools();input.setFocus();return;}
        if(action==GO||action==FIND||action==LOCAL){
            if(worker!=null)return;
            query=input.getText().trim();
            if(query.length()==0){input.setFocus();hint("请先输入关键词");return;}
            if(action!=LOCAL){shelf.searched(query);persistFeed();searchTools();}
            if(action==GO){while(getFieldCount()>4)delete(getField(4));placeholder();}
            if(action==GO){load();return;}
            app.pushScreen(new Reader(app,shelf,action==FIND?TOPIC:LOCAL,null,query));return;
        }
        if(action==PHOTO){if(n.photos()>0)app.pushScreen(new Gallery(app,n,value));return;}
        if(action>=SIZE&&action<=DARK){
            if(action==SIZE)Look.size=(Look.size+1)%3;
            if(action==QUALITY)Look.quality=(Look.quality+1)%3;
            if(action==DATA)Look.save=!Look.save;
            if(action==DARK)Look.night=!Look.night;
            shelf.theme++;settings();getField(action-SIZE).setFocus();persistFeed();return;
        }
        if(action==NEXT||action==PREV){
            if(worker!=null)return;
            target=number+(action==NEXT?1:-1);
            if(target>=1&&target<=lastPage)load();else target=number;
            return;
        }
        if(action==REFRESH){
            if(worker==null&&paged()){adding=false;target=1;}
            load();return;
        }
        if(action==STAR&&expanded!=null&&Note.index(shelf.saved,n.id,false)<0){
            Note copy=person(n);copy.id=n.id;copy.body=expanded;copy.photo=n.photo;
            copy.when=n.when;copy.stats=n.stats;n=copy;
        }
        if(action==FOLLOW||action==STAR){toggle(action==STAR?shelf.saved:shelf.following,n,action==FOLLOW);return;}
        if(action==UPDATE){app.pushScreen(new Updates(app));return;}
        app.pushScreen(new Reader(app,shelf,action==OPEN?DETAIL:action,n,value));
    }
    protected boolean keyChar(char k,int flags,int time){
        if(input!=null&&input.isFocus()){
            if(k=='\n'||k=='\r'){act(Note.digits(input.getText().trim())?GO:FIND,null,"");return true;}
            return super.keyChar(k,flags,time);
        }
        char c=Character.toLowerCase(k);
        if(page==START&&!ready)return super.keyChar(k,flags,time);
        if(page==DETAIL&&c=='y'){act(COPY,subject,"");return true;}
        if(offline&&c!='b')return super.keyChar(k,flags,time);
        if(page==START&&c=='d')act(SQUARE,null,"");
        else if(page==START&&c=='m')act(MINE,null,"");
        else if(page==SQUARE&&c=='h')act(POPULAR,null,"");
        else if(page==AUTHOR&&c=='g')act(ASSIGN,subject,"");
        else if((page==START||paged())&&c=='n')more();
        else if(page==START&&c=='o')act(SETTINGS,null,"");
        else if(page==START&&c=='t')top();
        else if(page==COMMENTS&&(c=='n'||c=='p'))act(c=='n'?NEXT:PREV,null,"");
        else if(page==DETAIL&&c=='l'&&subject.truncated()&&expanded==null)load();
        else if(page==DETAIL&&c=='p')act(PHOTO,subject,"");
        else if(c=='u')act(UPDATE,null,"");
        else if(c=='s'&&page!=SEARCH)act(SEARCH,null,"");
        else if(page==START&&c=='f')act(LIST,null,"");
        else if(page==START&&c=='b')act(SAVED,null,"");
        else if(page==START&&c=='r')act(REFRESH,null,"");
        else if(page==DETAIL&&c=='h')act(HOT,subject,"");
        else if(page==DETAIL&&c=='c')act(COMMENTS,subject,"");
        else if(page==DETAIL&&c=='b')act(STAR,subject,"");
        else if(page==AUTHOR&&c=='f'&&getFieldCount()>0)act(FOLLOW,subject,"");
        else if(c=='r'&&(paged()||page==SQUARE||page==COMMENTS||page==HOT||page==SEARCH))act(REFRESH,null,"");
        else return super.keyChar(k,flags,time);
        return true;
    }
    public boolean onClose(){
        closed=true;Work w=worker;worker=null;if(w!=null)w.web.stop();
        shelf.thumbs.cancel(this);
        if(page==START)Web.shutdown();
        return super.onClose();
    }
    public boolean isDirty(){return false;}
    protected void onObscured(){
        hidden=true;shelf.thumbs.cancel(this);super.onObscured();
    }
    protected void onExposed(){
        super.onExposed();hidden=false;invalidate();
        if(theme!=shelf.theme&&page==START&&ready){
            theme=shelf.theme;style();
            for(int i=getFieldCount()-1;i>=1;i--)delete(getField(i));
            paintData(null);
        }
        if(page==LIST||page==SAVED)library();
        if(page==MINE)mine();
        if(page==GROUPS)groups();
        if(page==GROUP||page==ARCHIVE||page==LOCAL)local();
        if(page==AUTHOR&&getFieldCount()>1){
            Field last=getField(getFieldCount()-1);
            if(last instanceof Tile&&((Tile)last).action==ASSIGN){
                delete(last);row("设置关注分组","G    "+Shelf.labels[shelf.group(subject.uid)],ASSIGN,subject);
            }
        }
        if(page==START&&ready&&seen!=shelf.changes){
            paintData(null);
            if(!Look.manual&&worker==null&&!shelf.following.isEmpty()&&timeline().isEmpty())load();
        }
    }
    void load(){
        if(worker!=null||offline)return;
        if(page==SEARCH&&input!=null)query=input.getText().trim();
        if(page==SEARCH&&query.length()==0){hint("请先输入昵称或 UID");return;}
        if(page==START&&ready&&shelf.following.isEmpty()){paintData(null);return;}
        shelf.thumbs.retry();
        worker=new Work();
        if(page==START&&ready&&timeline().isEmpty())paintData(null);
        else if(page==AUTHOR&&posts.isEmpty()){
            while(getFieldCount()>1)delete(getField(1));
            placeholder();
        }else if(getFieldCount()==0)placeholder();
        hint(worker.boot?"正在读取本地记录…":"正在加载…   Back 取消");
        new Thread(worker).start();
    }
    void persistFeed(){
        new Thread(new Runnable(){public void run(){shelf.store();}}).start();
    }
    final class Work implements Runnable {
        final Web web=new Web();
        final String term=query;
        final String after=adding?cursor:"";
        final boolean boot=page==START&&!ready;
        final Vector group=new Vector();
        final long started=System.currentTimeMillis();
        volatile String progress="";
        int failed,received;
        boolean dirty;
        Work(){
            if(page==START&&!boot)for(int i=0;i<shelf.following.size();i++)group.addElement(shelf.following.elementAt(i));
        }
        void pulse(){
            new Thread(new Runnable(){public void run(){
                while(worker==Work.this){
                    try{Thread.sleep(1000);}catch(Exception e){return;}
                    if(worker!=Work.this)return;
                    app.invokeLater(new Runnable(){public void run(){
                        if(worker==Work.this&&!hidden)hint(progress+web.stage+" · "+(System.currentTimeMillis()-started)/1000+" 秒   Back 取消");
                    }});
                }
            }}).start();
        }
        void stream()throws Exception{
            int consecutive=0;
            for(int j=0;j<group.size();j++){
                web.check();
                while(hidden||app.away){
                    Thread.sleep(250);web.check();
                }
                final String uid=((Note)group.elementAt(j)).uid;
                progress=(j+1)+"/"+group.size()+"  ";
                try{
                    web.failure="";
                    final Vector posts=web.load(Note.POSTS,uid);
                    consecutive=0;if(posts.isEmpty())continue;
                    received++;
                    app.invokeLater(new Runnable(){public void run(){
                        if(worker!=Work.this||closed)return;
                        int before=shelf.changes;
                        shelf.remember(uid,posts);
                        if(before!=shelf.changes)dirty=true;
                        if(!hidden&&seen!=shelf.changes)paintData(null);
                    }});
                }catch(Exception e){
                    failed++;
                    failure=web.failure.length()>0?web.failure:"暂时无法加载";
                    if(++consecutive>=2||web.restricted||failure.indexOf("403")>=0||"微博要求验证，已停止".equals(e.getMessage()))break;
                }
            }
        }
        Vector result=new Vector();
        String failure="";
        String full;
        public void run(){
            try{
                if(boot)shelf.read();else pulse();
                if(page==SEARCH)result=web.load(Note.digits(term)?Note.PROFILE:Note.SEARCH,term);
                if(page==SQUARE)result=web.load(Note.TRENDS,"");
                if(page==POPULAR)result=web.load(Note.POPULAR,"",target,after);
                if(page==AUTHOR)result=web.load(Note.POSTS,subject.uid,target,after);
                if(page==HOT)result=web.load(Note.HOT,subject.id);
                if(page==COMMENTS)result=web.load(Note.COMMENTS,subject.id,target);
                if(page==TOPIC)result=web.load(Note.TOPIC,term,target,after);
                if(page==DETAIL)full=web.full(subject.id);
                if(page==START&&!boot)stream();
            }catch(Throwable e){failure=web.failure.length()>0?web.failure:Note.clip(e.getMessage()==null?"数据处理失败":e.getMessage(),36);}
            app.invokeLater(new Runnable(){public void run(){
                if(worker!=Work.this||closed)return;
                worker=null;clearWaiting();
                if(boot){
                    ready=true;style();paintData(null);
                    if(shelf.error.length()>0)hint(shelf.error);
                    else if(!Look.manual&&!shelf.following.isEmpty())load();
                    else if(Look.manual)hint("启动刷新已关闭    R 刷新    D 广场");
                    return;
                }
                if(page==START){
                    if(dirty)persistFeed();
                    if(!hidden&&(seen!=shelf.changes||getFieldCount()<2))paintData(null);
                    if(failed>0&&received>0)failure="部分博主未刷新";
                }else if(page==DETAIL){
                    if(full!=null){
                        int split=subject.body.indexOf("\n\n转发 ");
                        expanded=full+(split<0?"":subject.body.substring(split));
                        detail();
                    }else{hint("保留预览    L 重试全文");return;}
                }else if(failure.length()==0){
                    if(page==COMMENTS){
                        if(target!=number&&result.isEmpty()){target=number;hint("暂无更多评论");return;}
                        number=target;
                    }
                    if(page==AUTHOR&&!adding){
                        int before=shelf.changes;shelf.remember(subject.uid,result);
                        if(before!=shelf.changes)persistFeed();
                        if(result.isEmpty())result=shelf.cached(subject.uid);
                    }
                    if(page==SQUARE){
                        if(!result.isEmpty()){shelf.ranks=result;shelf.ranksTime=System.currentTimeMillis();}
                        square(shelf.ranks);if(result.isEmpty())hint("暂无热搜   H 查看热门微博");
                    }else if(paged()){
                        if(page==POPULAR&&!adding&&!result.isEmpty()){shelf.popular=result;shelf.popularTime=System.currentTimeMillis();}
                        showPage(result);adding=false;
                    }else paintData(result);
                }
                if(failure.length()>0){
                    if(page==COMMENTS)target=number;
                    if(adding){adding=false;target=number;if(web.restricted)ended=true;}
                    if(web.restricted){
                        if(getFieldCount()==0)row("游客访问受限","返回上一页",HOME,null);
                        if(ended)endPages();
                        hint("微博限制游客访问，已保留当前内容");return;
                    }
                    if(getFieldCount()==0||page==AUTHOR&&getFieldCount()==1)row("重新加载","请检查 Wi-Fi 和日期",REFRESH,null);
                    hint(failure+"  R 重试");
                }else if(page==START&&received>0)hint("T 已读   R 刷新   N 更多   D 广场");
            }});
        }
    }
}

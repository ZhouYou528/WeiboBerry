package app.mweiboberry;

import java.io.IOException;
import net.rim.device.api.ui.Field;
import net.rim.device.api.ui.FieldChangeListener;
import net.rim.device.api.ui.UiApplication;
import net.rim.device.api.ui.component.ButtonField;
import net.rim.device.api.ui.component.LabelField;
import net.rim.device.api.ui.container.MainScreen;

/** Keep the updater reachable when adding screens to the application. */
public final class Starter extends UiApplication {
    public static final String VERSION = "1.0.0";
    volatile boolean away;

    public static void main(String[] args){new Starter().enterEventDispatcher();}
    private Starter(){pushScreen(new Reader(this));}
    public void activate(){away=false;super.activate();}
    public void deactivate(){away=true;Web.shutdown();super.deactivate();}
}

final class Updates extends MainScreen implements FieldChangeListener {
    private final Starter app;
    private final LabelField status=new LabelField("请连接 Wi-Fi，校准日期和时间。");
    private final ButtonField check=button("U  检查更新"),download=button("D  下载安装包"),install=button("I  确认安装");
    private Ota plan;
    private OtaFiles files;
    private volatile Job current;
    private boolean queued;

    private static ButtonField button(String s){return new ButtonField(s,ButtonField.CONSUME_CLICK);}
    Updates(Starter owner){
        app=owner;
        setTitle("WeiboBerry  "+Starter.VERSION);
        add(status);
        check.setChangeListener(this);add(check);
        download.setChangeListener(this);add(download);
        install.setChangeListener(this);add(install);
        add(new LabelField("Back 返回或退出"));
    }
    public void fieldChanged(Field field,int context){
        if(context!=FieldChangeListener.PROGRAMMATIC)start(field);
    }
    protected boolean keyChar(char key,int flags,int time){
        switch(Character.toLowerCase(key)){
            case 'u':start(check);return true;
            case 'd':start(download);return true;
            case 'i':start(install);return true;
        }
        return super.keyChar(key,flags,time);
    }
    public boolean onClose(){
        Job job=current;
        current=null;
        if(job!=null && job.link!=null)job.link.cancel();
        return super.onClose();
    }
    private void start(Field action){
        if(current!=null || app.away || queued)return;
        if(action==check){plan=null;files=null;}
        else if(action==install){
            if(files==null){status.setText("请先检查更新并下载完整安装包。");return;}
        }else if(plan==null){status.setText("请先检查更新。");return;}
        status.setText(action==check?"正在检查版本":action==download?"正在下载":"正在复核安装包");
        Job job=new Job(action,plan,files);
        current=job;
        try{new Thread(job).start();}
        catch(Throwable failed){current=null;status.setText("无法启动更新任务");}
    }
    private final class Job implements Runnable {
        final Field action;
        volatile FeedSocket link;
        Ota target;
        OtaFiles disk;
        boolean sent;
        String result;

        Job(Field command,Ota selected,OtaFiles folder){
            action=command;target=selected;disk=folder;
        }
        void active()throws IOException{
            if(current!=this)throw new IOException("已取消");
        }
        void progress(final int done){
            app.invokeLater(new Runnable(){
                public void run(){
                    if(current==Job.this)status.setText("正在核对文件 "+done+" / "+target.size.length);
                }
            });
        }
        void fetch()throws IOException{
            link=new FeedSocket();active();link.start();
            if(action==check){
                Ota found=new Ota(link.updateFile(null,-1));
                if(!found.newer(Starter.VERSION)){result="已是最新版本";return;}
                try{found.attachNotes(link.publicNotes(found));}
                catch(IOException optional){/* The manifest remains usable. */}
                target=found;
                result="可更新到 "+target.version+"  "+((target.bytes+1023)/1024)+" KiB\n"+target.notes;
                return;
            }
            if(!target.newer(Starter.VERSION))throw new IOException("版本无变化");
            OtaFiles dest=new OtaFiles(target);
            for(int i=0;i<target.size.length;i++){
                active();progress(i+1);
                if(dest.exists(i))continue;
                byte[] data=link.updateFile(target,i);active();
                dest.put(i,data);
            }
            disk=dest;
            result="校验完成，按 I 安装。\n"+disk.label;
        }
        public void run(){
            String stage="files";
            try{
                active();
                if(action==install){
                    String url=disk.verifiedJad();
                    stage="registry";
                    JadInstaller installer=new JadInstaller(app.getClass().getName());
                    active();
                    if(app.away)throw new IOException("请返回应用再安装");
                    boolean exit;
                    try{exit=installer.launch(url);}finally{stage=installer.stage();}
                    sent=true;
                    result=(exit?"请按 Back 退出，继续安装。":"请在系统界面确认安装。")+"\n"+disk.label;
                }else fetch();
            }catch(Throwable error){
                if(action==install){
                    result=JadInstaller.failure(error,stage)+"\n"+disk.label;
                    if("files".equals(stage))disk=null;
                }else{
                    if(action==download)disk=null;
                    String reason=error instanceof IOException?error.getMessage():error.getClass().getName();
                    if(reason==null||reason.length()>48||reason.indexOf('/')>=0)reason="读取失败";
                    if(link!=null&&link.timeout)reason="网络超时";
                    if(error instanceof SecurityException)reason="请检查网络和文件权限";
                    if("HTTP 404".equals(reason))reason=action==check?"未找到更新清单 (404)":"未找到安装文件 (404)";
                    result="更新失败  "+reason;
                    if(link!=null&&link.peer!=null&&!"T20 ready".equals(link.peer.at()))result+="\nTLS  "+link.peer.at();
                }
            }finally{
                if(link!=null)link.cancel();
            }
            app.invokeLater(new Runnable(){
                public void run(){
                    if(current!=Job.this)return;
                    current=null;plan=target;files=disk;queued=sent;status.setText(result);
                }
            });
        }
    }
}

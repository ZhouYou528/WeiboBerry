package app.mweiboberry;
import java.io.*;
import java.util.Vector;
import javax.microedition.rms.RecordStore;

public class ShelfCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(raw);
        for(int i=0;i<3;i++){
            d.writeByte(1);
            for(String s:new String[]{"123","22","昵称","正文","时间","评论",""})d.writeUTF(s);
        }
        RecordStore.data=raw.toByteArray();
        Shelf a=new Shelf();a.read();
        check(a.error.equals("")&&a.following.size()==1&&a.saved.size()==1&&a.cached("22").size()==1&&!a.fresh("22"));
        Note n=new Note("22","昵称");n.id="124";n.avatar="https://tvax4.sinaimg.cn/x.jpg?foo";
        Vector v=new Vector();v.addElement(n);a.remember("22",v);a.remember("22",v);
        check(a.fresh("22")&&a.recent.size()==2&&a.recent.firstElement()==n);
        int before=a.changes;a.merge(v);check(a.changes==before);
        a.readId="124";Look.night=true;Look.size=2;Look.save=true;Look.quality=0;
        a.store();Look.night=false;Look.size=1;Look.save=false;Look.quality=1;
        Shelf b=new Shelf();b.read();
        check(b.readId.equals("124")&&b.initialized&&Look.night&&Look.size==2&&Look.save&&Look.quality==0);
        check(b.saved.size()==1&&b.following.size()==1&&b.cached("22").size()==2);
        check(((Note)b.following.firstElement()).avatar.equals("https://tvax4.sinaimg.cn/x.jpg"));
        for(int i=0;i<6;i++)a.remember(""+(30+i),v);
        check(!a.fresh("22")&&a.cached("22").size()==2&&a.fresh("35"));
        for(int j=0;j<14;j++)b.searched("词"+j);
        b.searched("词5");b.assign("22",2);Look.spacing=2;Look.manual=true;b.store();Look.manual=false;
        Shelf reopened=new Shelf();Look.spacing=1;reopened.read();
        check(reopened.history.size()==10&&reopened.history.firstElement().equals("词5"));
        check(reopened.local("昵称",2,false).size()==2&&reopened.local("昵称",1,false).isEmpty());
        check(reopened.local("正文",-1,true).size()==1&&Look.spacing==2&&Look.manual);
        check(reopened.group("22")==2);
        reopened.history.removeAllElements();reopened.store();Shelf clean=new Shelf();clean.read();
        check(clean.history.size()==0&&clean.group("22")==2);
        RecordStore.data=new byte[]{10};Shelf broken=new Shelf();broken.read();broken.store();
        check(broken.locked&&RecordStore.data.length==1);
        System.out.println("PASS local filter, history, groups, spacing, damaged record protection");
        System.out.println("PASS legacy RMS, merge, avatar, memory eviction");
    }
}

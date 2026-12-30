package app.mweiboberry;
import java.util.concurrent.*;

class Reader {
    boolean offline;volatile boolean hidden,closed,away;
    Reader app=this;
    void invokeLater(Runnable r){r.run();}
}
class Web {
    static int calls;
    static CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
    byte[] photo(String url,int cap)throws Exception{
        calls++;entered.countDown();release.await(5,TimeUnit.SECONDS);
        return new byte[]{5,6};
    }
    void stop(){release.countDown();}
}
public class QueueCheck extends ImageRow {
    QueueCheck(){super(0);}
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String warm="https://wx1.sinaimg.cn/square/a.jpg",cold=warm+"2";
        new PictureStore().put(warm,new byte[]{1,2},System.currentTimeMillis());
        Reader page=new Reader();Thumbs t=new Thumbs();
        QueueCheck a=new QueueCheck(),b=new QueueCheck(),c=new QueueCheck();
        check(t.get(cold,page,54,a)==null);
        check(Web.entered.await(2,TimeUnit.SECONDS));
        for(int i=0;i<20;i++)t.get(cold,page,54,b);
        t.get(warm+"?temp",page,54,c);
        check(c.painted.await(2,TimeUnit.SECONDS));
        check(t.get(warm,page,54,c)!=null&&Web.calls==1&&a.painted.getCount()==1);
        Web.release.countDown();
        check(a.painted.await(2,TimeUnit.SECONDS)&&b.painted.await(2,TimeUnit.SECONDS));
        check(Web.calls==1);
        page.offline=true;
        t.get(cold+"offline",page,54,c);
        QueueCheck sentinel=new QueueCheck();
        t.get(warm,page,53,sentinel);
        check(sentinel.painted.await(2,TimeUnit.SECONDS));
        Thread.sleep(100);
        check(Web.calls==1);
        page.offline=false;
        t.warm(cold+"prefetch",page,54);
        Thread.sleep(100);check(Web.calls==1);
        System.out.println("PASS cache-only offline and adjacent prefetch");
        System.out.println("PASS warm cache during stalled network, shared request, row repaint");
    }
}

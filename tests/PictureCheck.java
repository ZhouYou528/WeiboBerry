package app.mweiboberry;
import java.util.Arrays;
import javax.microedition.rms.RecordStore;
public class PictureCheck {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String key=PictureStore.key("https://wx2.sinaimg.cn/square/test.jpg?token=abc");
        ok(key.endsWith("test.jpg"));
        PictureStore cache=new PictureStore();
        long t=1000;
        byte[] a=new byte[]{1,2,3};
        ok(cache.get(key,t)==null);
        cache.put(key,a,t);
        cache=new PictureStore();
        ok(Arrays.equals(a,cache.get(key,t+100)));
        ok(cache.get(key,t-1)==null&&cache.get(key,t+PictureStore.AGE)==null);
        cache.put(key+"?param",a,t);
        ok(cache.get(key+"?param",t)==null);
        cache.put("large",new byte[PictureStore.LIMIT+1],t);
        ok(cache.get("large",t)==null);
        // Equal Java hashes must never return another URL's bytes.
        ok("AaAa".hashCode()=="BBBB".hashCode());
        cache.put("AaAa",a,t+10);cache.put("BBBB",new byte[]{4},t+20);
        ok(cache.get("AaAa",t+20)[0]==1&&cache.get("BBBB",t+20)[0]==4);
        cache.put("AaBB",a,t+30);
        ok(cache.get("AaAa",t+30)==null&&cache.get("BBBB",t+30)[0]==4);
        for(int i=0;i<300;i++)cache.put(key+i,a,t+i);
        ok(RecordStore.count<=64);
        for(int j=0;j<RecordStore.count;j++)RecordStore.records[j]=new byte[]{0};
        ok(cache.get(key+299,t+300)==null);
        RecordStore.full=true;
        cache.put("fail",a,t);ok(cache.get("fail",t)==null);
        System.out.println("PASS RMS restart, expiry, query removal, collisions, capacity, damage, storage failure");
    }
}

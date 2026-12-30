#!/bin/sh
set -eu
root=$(mktemp -d)
# The SDK contains native declarations only. Exercise the same parser with desktop org.json.
sed 's/import org.json.me./import org.json./' src/app/mweiboberry/Note.java > "$root/Note.java"
"$BILI_JDK/bin/javac" -encoding UTF-8 -cp "$JSON_JAR" -d "$root" "$root/Note.java" tests/ReaderCheck.java
"$BILI_JDK/bin/java" -cp "$root:$JSON_JAR" app.mweiboberry.ReaderCheck "$@"
cat >"$root/RecordStore.java" <<'JAVA'
package javax.microedition.rms;
public class RecordStore {
    public static byte[] data;
    public static RecordStore openRecordStore(String s,boolean create){return new RecordStore();}
    public int getNumRecords(){return data==null?0:1;}
    public byte[] getRecord(int id){return data;}
    public void addRecord(byte[] a,int start,int len){data=a;}
    public void setRecord(int id,byte[] a,int start,int len){data=a;}
    public void closeRecordStore(){}
}
JAVA
echo 'package app.mweiboberry; final class Thumbs {}' >"$root/Thumbs.java"
"$BILI_JDK/bin/javac" -encoding UTF-8 -cp "$root:$JSON_JAR:$BB_SDK/net_rim_api.jar" -d "$root" src/app/mweiboberry/Look.java "$root/RecordStore.java" "$root/Thumbs.java" src/app/mweiboberry/Shelf.java tests/ShelfCheck.java
"$BILI_JDK/bin/java" -cp "$root:$JSON_JAR:$BB_SDK/net_rim_api.jar" app.mweiboberry.ShelfCheck
cat >"$root/RecordStore.java" <<'JAVA'
package javax.microedition.rms;
public class RecordStore {
    public static byte[][] records=new byte[64][];
    public static int count;
    public static boolean full;
    public static RecordStore openRecordStore(String name,boolean create){
        if(full)throw new IllegalStateException();
        return new RecordStore();
    }
    public int getNumRecords(){return count;}
    public byte[] getRecord(int id){return records[id-1];}
    public int getRecordSize(int id){return records[id-1].length;}
    public int addRecord(byte[] a,int start,int len){records[count++]=a;return count;}
    public void setRecord(int id,byte[] a,int start,int len){records[id-1]=a;}
    public void closeRecordStore(){}
}
JAVA
"$BILI_JDK/bin/javac" -encoding UTF-8 -d "$root" "$root/RecordStore.java" src/app/mweiboberry/PictureStore.java tests/PictureCheck.java
"$BILI_JDK/bin/java" -cp "$root" app.mweiboberry.PictureCheck
cat >"$root/Field.java" <<'JAVA'
package net.rim.device.api.ui;
public class Field {
    public java.util.concurrent.CountDownLatch painted=new java.util.concurrent.CountDownLatch(1);
    protected Field(long flags){}
    protected void invalidate(){painted.countDown();}
    public Object getManager(){return this;}
}
JAVA
cat >"$root/Bitmap.java" <<'JAVA'
package net.rim.device.api.system;
public class Bitmap {
    public static final int FILTER_BILINEAR=1;
    public Bitmap(int w,int h){}
    public int getWidth(){return 80;}
    public int getHeight(){return 80;}
    public void scaleInto(int a,int b,int c,int d,Bitmap e,int f,int g,int h,int i,int j){}
}
JAVA
cat >"$root/EncodedImage.java" <<'JAVA'
package net.rim.device.api.system;
public class EncodedImage extends Bitmap {
    public EncodedImage(){super(80,80);}
    public static EncodedImage createEncodedImage(byte[] b,int i,int n){return new EncodedImage();}
    public Bitmap getBitmap(){return this;}
}
JAVA
"$BILI_JDK/bin/javac" -encoding UTF-8 -cp "$root" -d "$root" "$root/Field.java" "$root/Bitmap.java" "$root/EncodedImage.java" src/app/mweiboberry/Thumbs.java tests/QueueCheck.java
"$BILI_JDK/bin/java" -cp "$root" app.mweiboberry.QueueCheck

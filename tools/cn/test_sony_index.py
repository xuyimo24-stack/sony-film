"""Exercise the real SonyPhotoIndex with an in-memory provider and virtual files only."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "app/src/com/filmsim/cn/SonyPhotoIndex.java"
STUBS = {
    "Uri": """package android.net;
public final class Uri {
    public final String path;
    public Uri(String s) { path = s; }
}""",
    "ContentUris": """package android.content;
import android.net.Uri;
public final class ContentUris {
    public static Uri withAppendedId(Uri u, long id) { return new Uri(u.path + "/" + id); }
}""",
    "ContentResolver": """package android.content;
import android.net.Uri;
import android.database.Cursor;
public abstract class ContentResolver {
    public abstract Cursor query(Uri u, String[] cols, String where, String[] args, String order);
}""",
    "Cursor": """package android.database;
public interface Cursor {
    int getColumnIndex(String key);
    int getColumnIndexOrThrow(String key);
    boolean isNull(int i);
    String getString(int i);
    int getInt(int i);
    long getLong(int i);
    boolean moveToNext();
    void close();
}""",
    "AvindexContentInfo": """package com.sony.scalar.media;
public class AvindexContentInfo {
    public static final int PROTECT_OFF=0, PROTECT_ON=1, READ_WRITE=0, READ_ONLY=1;
    public static final String TAG_DCF_TBL_FILE_NAME="name", TAG_DCF_TBL_DIR_NAME="dir",
        TAG_DCF_TBL_PROTECT_INFO="protect", TAG_FILE_SYSTEM_PROTECT_INFO="mode";
    public String name="DSC01234.JPG", dir="100MSDCF";
    public int protect, mode;
    public String getAttribute(String t) { return "name".equals(t) ? name : dir; }
    public int getAttributeInt(String t, int fallback) { return "protect".equals(t) ? protect : mode; }
}""",
    "AvindexStore": """package com.sony.scalar.provider;
import android.net.Uri;
import android.content.ContentResolver;
import com.sony.scalar.media.AvindexContentInfo;
public class AvindexStore {
    public static String[] cards;
    public static String[] getExternalMediaIds() { return cards; }
    public static class Images {
        public static class Media {
            public static final String _ID="_id", DATA="_data", EXIST_JPEG="jpg", EXIST_RAW="raw",
                EXIST_MPO="mpo", CONTENT_CREATED_UTC_DATE_TIME="utc";
            public static final Uri EXTERNAL_CONTENT_URI=new Uri("external");
            public static int calls, open, lookups;
            public static boolean supported, accepted, exists, hang, changed;
            public static AvindexContentInfo info;
            public static Uri getContentUri(String id) {
                if (!supported) throw new NoSuchMethodError();
                return new Uri("card/" + id);
            }
            public static AvindexContentInfo getImageInfoFull(String data) {
                lookups++;
                assert data.equals("avindex://photo");
                if (changed) cards=new String[]{"replace"};
                return info;
            }
            public static boolean deleteImage(ContentResolver cr, Uri u, long id) {
                assert ++calls==1 && open==0 && u.path.equals("card/one") && id==4500000000L;
                if (!supported) throw new NoSuchMethodError();
                if (accepted && !hang) exists=false;
                return accepted;
            }
        }
    }
}""",
    "IndexCheck": r"""package com.filmsim.cn;
import android.database.Cursor;
import android.net.Uri;
import android.content.ContentResolver;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import com.sony.scalar.media.AvindexContentInfo;
import java.io.File;
import java.util.*;
public class IndexCheck extends ContentResolver {
    static class Rows implements Cursor {
        Object[][] rows;
        List<String> cols;
        int pos=-1;
        Rows(String keys, Object[]... rows) { this.rows=rows; cols=Arrays.asList(keys.split(" ")); Media.open++; }
        public int getColumnIndex(String key) {return cols.indexOf(key);}
        public int getColumnIndexOrThrow(String key) {
            int i=cols.indexOf(key); if (i<0) throw new IllegalArgumentException(); return i;
        }
        public boolean isNull(int i) {return rows[pos][i]==null;}
        public String getString(int i) {return (String)rows[pos][i];}
        public int getInt(int i) {return (Integer)rows[pos][i];}
        public long getLong(int i) {return (Long)rows[pos][i];}
        public boolean moveToNext(){return ++pos<rows.length;}
        public void close(){Media.open--;}
    }
    final String scenario;
    IndexCheck(String s){scenario=s;}
    boolean is(String s){return s.equals(scenario);}
    public Cursor query(Uri u,String[] cols,String where,String[] args,String order) {
        assert where==null && args==null;
        if ("external".equals(u.path)) {
            assert cols.length==1 && cols[0].equals("_data");
            return new Rows("_data",new Object[]{"avindex://photo"});
        }
        if ("card/one".equals(u.path)) {
            assert order.equals("utc DESC") && cols.length==2;
            if (is("query")) throw new IllegalArgumentException();
            if (is("noid")) return new Rows("_data",new Object[]{"avindex://photo"});
            return new Rows("_id _data",new Object[]{4500000000L,"avindex://photo"},new Object[]{2L,"avindex://older"});
        }
        assert u.path.equals("card/one/4500000000");
        if (is("missing")) return null;
        String keys="raw jpg _id mpo _data";
        Object[] row={is("pair") || is("arw") ? 1 : 0, is("arw") ? 0 : 1,
            is("id") ? 5L : 4500000000L,is("mpo") ? 1 : 0, is("data") ? "avindex://other" : "avindex://photo"};
        if (is("null")) row[0]=null;
        if (is("ambiguous")) return new Rows(keys,row,row);
        return new Rows(keys,row);
    }
    void check() {
        AvindexStore.cards=new String[]{"one"};
        Media.supported=!is("legacy");
        Media.info=new AvindexContentInfo();
        Media.lookups=Media.calls=0;
        Media.accepted=!is("rejected");
        Media.exists=true;
        Media.hang=is("stale");
        Media.changed=is("swap");
        List<SonyPhotoIndex.Entry> list=SonyPhotoIndex.list(this);
        assert Media.lookups==0 && Media.open==0;
        SonyPhotoIndex.Entry e=list.get(0);
        assert e.data.equals("avindex://photo");
        if (is("legacy") || is("query") || is("noid")) assert e.id<0;
        else assert list.size()==2 && list.get(1).id==2 && e.id==4500000000L;
        if (is("other")) AvindexStore.cards=new String[]{"other"};
        if (is("multiple")) AvindexStore.cards=new String[]{"one","two"};
        if (is("protected")) Media.info.protect=1;
        if (is("readonly")) Media.info.mode=1;
        if (is("unknown")) Media.info.protect=2;
        if (is("missingMode")) Media.info.mode=-1;
        if (is("folder")) Media.info.dir="101MSDCF";
        if (is("file")) Media.info.name="DSC01235.JPG";
        if (is("arw")) Media.info.name="DSC01234.ARW";
        if (is("unsupported")) Media.supported=false;
        File file=new File("100MSDCF",is("arw")?"DSC01234.ARW":"DSC01234.JPG"){
            public boolean exists(){return Media.exists;}
            public boolean isFile(){return Media.exists;}
            public boolean canWrite(){return !is("locked");}
        };
        String result=SonyPhotoIndex.delete(this,e,file);
        boolean success=is("jpg") || is("arw");
        assert (result==null)==success : scenario;
        assert Media.exists!=success && Media.open==0 : scenario;
        assert Media.calls==(success || is("rejected") || is("stale") ? 1 : 0) : scenario;
    }
    public static void main(String[] args){
        String[] cases=("jpg arw rejected stale legacy query noid other multiple swap missing data id null ambiguous " +
            "pair mpo protected readonly unknown missingMode folder file unsupported locked").split(" ");
        for (String s: cases) new IndexCheck(s).check();
        System.out.println("PASS: "+cases.length+" synthetic Sony playback and guarded deletion cases.");
    }
}"""
}


def test():
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        files = [str(SOURCE)]
        for name, text in STUBS.items():
            path = root / (name + ".java")
            path.write_text(text)
            files.append(str(path))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + files, check=True)
        subprocess.run(["java", "-ea", "-cp", tmp, "com.filmsim.cn.IndexCheck"], check=True)


if __name__ == "__main__":
    test()

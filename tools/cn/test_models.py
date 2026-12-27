"""Test the actual camera selector with synthetic ScalarProperties and APK asset inputs."""
import subprocess as sp
import tempfile
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[2]
CODE=ROOT/'app/src/com/filmsim/cn/BodyProfile.java'

def model_ids():
    ids = re.findall(r'"((?:ILCE|DSC)-[A-Z0-9]+)"', CODE.read_text().split('private static final String[] REPORTED')[0])
    assert len(ids) == len(set(ids)) == 25
    return ids

def test():
    with tempfile.TemporaryDirectory() as tmp:
        d=Path(tmp)
        (d/'AssetManager.java').write_text('''package android.content.res;
import java.io.*;
public final class AssetManager {
 public String asset;
 public InputStream open(String path) throws IOException {
    if (asset==null || !path.equals("target-body.txt")) throw new IOException();
    return new ByteArrayInputStream(asset.getBytes("US-ASCII"));
 }
}
''')
        (d/'Build.java').write_text('package android.os; public class Build {public static String MODEL="ScalarA";}')
        (d/'ScalarProperties.java').write_text('''package com.sony.scalar.sysutil;
public class ScalarProperties {
 public static final String PROP_MODEL_NAME="model.name";
 public static String model;
 public static String getString(String key){
  assert "model.name".equals(key);
  if ("missing".equals(model)) throw new NoSuchMethodError();
  if ("failed".equals(model)) throw new IllegalStateException();
  return model;
 }
}
''')
        (d/'Check.java').write_text(r'''package com.filmsim.cn;
import android.content.res.AssetManager;
import android.os.Build;
import com.sony.scalar.sysutil.ScalarProperties;
import java.util.*;
public class Check {
 public static void main(String[] ids){
  AssetManager a=new AssetManager();
  Set<String> reports=new HashSet<>(Arrays.asList("ILCE-7M2","ILCE-7RM2","ILCE-7SM2","ILCE-7S","ILCE-7","ILCE-6500"));
  for (String id : ids){
   ScalarProperties.model="  Sony "+id.toLowerCase(Locale.US)+" ";
   BodyProfile body=BodyProfile.current();
   assert body.model.equals(id) && body.supported;
   assert body.experimental==!reports.contains(id);
   assert body.jpegOnly==id.equals("ILCE-7S");
   assert body.compact==!id.startsWith("ILCE-7");
   for (String target : ids){
    a.asset=target+"\n";
    assert body.allowsTarget(a)==id.equals(target);
   }
   a.asset="AUTO\n"; assert body.allowsTarget(a);
   for(String bad : new String[]{null,"","*\n","AUTOX","AUTO\nAUTO","other"}){
    a.asset=bad; assert !body.allowsTarget(a);
   }
  }
  a.asset="AUTO";
  for(String bad : new String[]{null,"","  ","missing","failed","NEX-5R","NEX-6","NEX-5T","ILCE-7M3","ILCE-7RM3","ILCE-6400","ILCE-6100","ILCE-6600","ILCE-6700","ILCE-7C","ZV-E10","ZV-E10M2","DSC-RX100M5A","DSC-RX100M6","ILCE-7S3","ILCE-7M2x","ScalarA"}){
   ScalarProperties.model=bad;
   assert !BodyProfile.current().allowsTarget(a);
  }
  Build.MODEL="ILCE-6000";
  ScalarProperties.model="missing"; assert BodyProfile.current().model.equals("ILCE-6000");
  ScalarProperties.model="ILCE-7M3"; assert !BodyProfile.current().allowsTarget(a);
  System.out.println("PASS: 25 model matches, 600 cross-model rejections, auto selection, unsupported models, invalid targets and fallback.");
 }
}''')
        sp.run(['javac','-encoding','UTF-8','-d',tmp,str(CODE)]+[str(p) for p in d.glob('*.java')],check=True)
        sp.run(['java','-ea','-cp',tmp,'com.filmsim.cn.Check']+model_ids(),check=True)
if __name__=='__main__':
    test()

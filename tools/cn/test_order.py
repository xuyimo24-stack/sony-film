"""Run the application's real library and menu-order methods on a local JVM using disk assets."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess as sp
import os
ROOT=Path(__file__).resolve().parents[2]
src=ROOT/'app/src/com/filmsim/cn'
activity=(src/'FilmSimActivity.java').read_text()
def method(signature):
    i=activity.index('    private '+signature)
    return activity[i:activity.index('\n    }',i)+6]
with TemporaryDirectory() as d:
    dest=Path(d)
    (dest/'AssetManager.java').write_text("""package android.content.res;
import java.io.*;
public class AssetManager {
 public InputStream open(String name)throws IOException { return new FileInputStream(new File("app/assets",name)); }
}
""")
    (dest/'LibraryCheck.java').write_text("""package com.filmsim.cn;
import java.util.*;
import java.io.*;
import android.content.res.AssetManager;
final class CustomLuts { static final String BRAND="My LUTs"; }
class LibraryCheck {
 private FilmLibrary library;
 private static final String FAVOURITES="Favourites";
 private final Set<String> favourites=new LinkedHashSet<String>();
""" + '\n'.join(method(sig) for sig in ['static String favKey(', 'boolean isFavourite(', 'List<String> menuBrands(', 'List<FilmLibrary.Film> menuFilms('])+"""
 static final String[] expected={"153.bin","132.bin","154.bin","359.bin","360.bin","361.bin","362.bin","363.bin","364.bin","365.bin","366.bin","367.bin","368.bin","369.bin","370.bin","371.bin","372.bin","373.bin","374.bin","375.bin"};
 void verify() {
   List<String> groups=menuBrands();
   assert groups.subList(0,4).equals(Arrays.asList("Fujifilm","Hasselblad","Leica","Ricoh"));
   assert menuFilms("Fujifilm").size()==63;
   assert menuFilms("Hasselblad").size()==3;
   assert menuFilms("Leica").size()==4;
   assert menuFilms("Ricoh").size()==10;
   assert FilmNames.brand("Ricoh").equals("理光 GR");
   String[] labels={"正片","负片","高反差黑白","电影黄","电影绿","漂白旁路","复古","交叉冲洗","柔调黑白","硬调黑白"};
   for(int k=0;k<10;k++){
     FilmLibrary.Film f=menuFilms("Ricoh").get(k);
     assert f.file.equals(expected[k+10]) && FilmNames.film(f.name).equals(labels[k]);
     assert f.type.equals("Black & white")== (k==2 || k==8 || k==9);
   }
   for(int k=0;k<3;k++) assert menuFilms("Fujifilm").get(k).file.equals(expected[k]);
   FilmLibrary.Film w=null;
   for(String key:expected){w=library.step(w,1);assert key.equals(w.file);}
   Set<String> distinct=new HashSet<>();
   for(int k=0;k<library.all().size();k++){
     assert distinct.add(favKey(w));
     assert library.step(library.step(w,-1),1)==w;
     w=library.step(w,1);
   }
   assert w.file.equals("375.bin");
   assert library.step(library.step(null,-1),1)==library.all().get(0);
 }
 public static void main(String[] args)throws Exception{new LibraryCheck().test();}
 void test()throws Exception {
   AssetManager assets=new AssetManager();
   library=new FilmLibrary(assets);
   assert library.all().size()==376;
   verify();
   for(FilmLibrary.Film f:library.all()){
     FilmLibrary.Look look=FilmLibrary.load(assets,f);
     if(Integer.parseInt(f.file.split("[.]")[0])<359)continue;
     for(int mix=0;mix<=100;mix+=5){
       FilmLook transformed=new FilmLook(look.gamma,look.matrix,mix);
       int[] colours={0xFF000000,0xFF777777,0xFFFFFFFF,0xFFCC9966,0xFF1E7A65,0xFF9933CC};
       int[] copy=colours.clone();
       transformed.apply(copy,0,copy.length);
       if(mix==0)assert Arrays.equals(copy,colours);
       if(mix==100 && f.type.equals("Black & white")) for(int c:copy) assert (c&255)==((c>>8)&255)&&(c&255)==((c>>16)&255);
       if(mix==100)assert !Arrays.equals(copy,colours);
     }
   }
   favourites.add("Fujifilm|X-Trans Classic Neg");
   favourites.add("Leica|M Street");
   favourites.add("Ricoh|GR Positive Film");
   verify();
   assert menuBrands().get(4).equals(FAVOURITES);
   assert menuFilms(FAVOURITES).get(0).file.equals("153.bin");
   assert menuFilms(FAVOURITES).get(1).file.equals("365.bin");
   assert menuFilms(FAVOURITES).get(2).file.equals("366.bin");
   FilmLibrary.Film lut=new FilmLibrary.Film("custom:01.BIN","Test",CustomLuts.BRAND,"Custom",0f,new File("01.BIN"));
   for(int i=0;i<2;i++) {
     library.setCustom(Collections.singletonList(lut));
     assert library.all().size()==377;
     assert menuBrands().get(5).equals(CustomLuts.BRAND);
     assert library.all().get(20)==lut;
     verify();
   }
   favourites.clear();
   assert menuBrands().get(4).equals(CustomLuts.BRAND);
   library.setCustom(Collections.<FilmLibrary.Film>emptyList());
   assert library.all().size()==376;
   verify();
   System.out.println("PASS: all 376 profiles loaded; 17 x 21 intensity levels; zero strength identity and full monochrome; wheel wrap; Fn with favourites and repeated card LUT reload.");
 }
}
""")
    sp.run(['javac','-encoding','UTF-8','-d',str(dest),str(src/'FilmLibrary.java'),str(src/'FilmLook.java'),str(src/'FilmNames.java'),str(dest/'AssetManager.java'),str(dest/'LibraryCheck.java')],check=True)
    sp.run(['java','-ea','-cp',str(dest),'com.filmsim.cn.LibraryCheck'],cwd=ROOT,check=True)

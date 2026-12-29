"""Run the actual focus selector against a synthetic camera. No hardware calls or Android SDK required."""
from pathlib import Path
import subprocess as sp
import tempfile

ROOT = Path(__file__).resolve().parents[2]
CAMERA = r"""package android.hardware;
import java.util.*;
public class Camera {
    public static class Parameters {
        public String mode, drive;
        public List<String> modes, drives;
        public String getFocusMode() {return mode;}
        public List<String> getSupportedFocusModes() {return modes;}
        public void setFocusMode(String value) {mode=value;}
    }
    public Parameters state=new Parameters();
    public int writes;
    public boolean reject, ignore, unreadable, breakReadback;
    public Parameters getParameters() {
        if (unreadable) throw new IllegalStateException();
        return state;
    }
    public void setParameters(Parameters p) {
        writes++;
        if (reject) throw new IllegalArgumentException();
        if (ignore) return;
        if (p.mode!=null) state.mode=p.mode;
        if (p.drive!=null) state.drive=p.drive;
        if (breakReadback) unreadable=true;
    }
}"""
SONY = r"""package com.sony.scalar.hardware;
import android.hardware.Camera;
import android.hardware.Camera.Parameters;
import java.util.*;
public class CameraEx {
    public Camera c=new Camera();
    public Parameters caps=new Parameters();
    public boolean missing;
    public Camera getNormalCamera(){return c;}
    public Parameters getSupportedParameters(){return caps;}
    public Parameters createEmptyParameters(){return new Parameters();}
    public ParametersModifier createParametersModifier(Parameters p){return new ParametersModifier(p);}
    public class ParametersModifier {
        private final Parameters p;
        public ParametersModifier(Parameters p){this.p=p;}
        public List<String> getSupportedAutoFocusModes(){
            if(missing) throw new NoSuchMethodError();
            return p.drives;
        }
        public String getAutoFocusMode(){if(missing) throw new NoSuchMethodError(); return p.drive;}
        public void setAutoFocusMode(String value){if(missing) throw new NoSuchMethodError(); p.drive=value;}
    }
}"""
TEST = r"""package com.filmsim.cn;
import com.sony.scalar.hardware.CameraEx;
import java.util.Arrays;
public class CheckFocus {
    static int cases;
    static void expect(boolean ok){if(!ok)throw new AssertionError("check "+(cases+1)); cases++;}

    static void checkRejectedSwitch() {
        CameraEx ex=new CameraEx();
        FocusModes m=new FocusModes();
        ex.caps.modes=Arrays.asList("af-s","af-c","manual");
        ex.c.state.mode="af-s";
        expect(m.step(ex,true,1)==null && m.label().startsWith("AF-C"));
        ex.c.reject=true;
        expect(m.step(ex,true,1)!=null && m.label().startsWith("AF-C"));
        m.beforeClose(ex);
        ex.c.reject=false;
        ex.c.state.mode="af-s";
        m.reopen(ex,true);
        expect(m.label().startsWith("AF-C"));
    }

    static void checkBodyChangeBeforeClose() {
        CameraEx ex=new CameraEx();
        FocusModes m=new FocusModes();
        ex.caps.modes=Arrays.asList("auto","dmf","manual");
        ex.caps.drives=Arrays.asList("af-s","af-c");
        ex.c.state.mode="auto"; ex.c.state.drive="af-s";
        expect(m.step(ex,true,1)==null && m.label().startsWith("AF-C"));
        ex.c.state.mode="manual";
        m.beforeClose(ex);
        int before=ex.c.writes;
        m.reopen(ex,true);
        expect(m.manual() && ex.c.writes==before);

        expect(m.step(ex,true,1)==null && m.label().startsWith("AF-S"));
        ex.c.unreadable=true;
        m.beforeClose(ex);
        ex.c.unreadable=false; ex.c.state.mode="dmf";
        before=ex.c.writes;
        m.reopen(ex,true);
        expect(m.label().startsWith("DMF") && ex.c.writes==before);
    }

    static void checkHalfPress() {
        CameraEx ex=new CameraEx();
        FocusModes m=new FocusModes();
        ex.caps.modes=Arrays.asList("auto","dmf","manual");
        ex.caps.drives=Arrays.asList("af-s","af-c");
        ex.c.state.mode="auto"; ex.c.state.drive="af-s";
        m.refresh(ex,true);

        ex.c.state.mode="manual";
        expect(!m.manual() && m.manual(ex));
        m.refresh(ex,true);
        ex.c.state.mode="dmf";
        expect(m.manual() && !m.manual(ex));

        ex.c.unreadable=true;
        expect(m.manual(ex) && ex.c.writes==0);
    }

    public static void main(String[] args) {
        CameraEx ex=new CameraEx();
        FocusModes m=new FocusModes();
        ex.caps.modes=Arrays.asList("auto","dmf","manual","macro","continuous-video");
        ex.caps.drives=Arrays.asList("af-a","af-s","movie","af-c");
        ex.c.state.mode="auto"; ex.c.state.drive="af-s";
        m.reopen(ex,true);
        expect(ex.c.writes==0 && m.label().startsWith("AF-S"));
        expect(m.step(ex,true,1)==null && m.label().startsWith("AF-C"));
        expect(m.step(ex,true,1)==null && m.label().startsWith("DMF") && !m.manual());
        expect(m.step(ex,true,1)==null && m.manual() && m.label().startsWith("MF"));
        expect(m.step(ex,true,1)==null && "auto".equals(ex.c.state.mode) && "af-s".equals(ex.c.state.drive));
        expect(m.step(ex,true,-1)==null && m.manual());
        ex.c.state.mode="auto";m.reopen(ex,true);
        expect(m.manual());
        m.reset();ex.c.state.mode="auto";ex.c.state.drive="af-c";
        m.reopen(ex,true);
        expect(m.label().startsWith("AF-C"));
        expect(m.step(ex,false,1)==null && m.label().startsWith("AF-A"));
        ex.c.ignore=true;
        expect(m.step(ex,false,1)!=null && m.label().startsWith("AF-A"));
        ex.c.ignore=false;ex.c.reject=true;
        expect(m.step(ex,false,1)!=null && m.label().startsWith("AF-A"));
        ex.c.reject=false;
        ex.caps.modes=Arrays.asList("manual");ex.c.state.mode="manual";
        int before=ex.c.writes;
        expect(m.step(ex,true,1)!=null && ex.c.writes==before && m.manual());
        ex.caps.modes=null;ex.caps.drives=null;
        expect(m.step(ex,true,-1)!=null && ex.c.writes==before);
        ex.caps.modes=Arrays.asList("auto","manual");ex.missing=true;
        expect(m.step(ex,true,1)==null && m.label().startsWith("AF ") && !m.manual());
        ex.c.state.mode="fixed";before=ex.c.writes;
        expect(m.step(ex,true,1)!=null && before==ex.c.writes);
        ex.missing=false;ex.caps.modes=Arrays.asList("af-c","af-s","manual");
        ex.c.state.mode="af-s";
        expect(m.step(ex,true,1)==null && m.label().startsWith("AF-C"));
        ex.c.breakReadback=true;
        expect(m.step(ex,true,1)!=null && "机身设置".equals(m.label()));
        before=ex.c.writes;
        expect(m.step(ex,true,1)!=null && before==ex.c.writes);
        m.refresh(null,true);expect("机身设置".equals(m.label()));
        checkRejectedSwitch();
        checkBodyChangeBeforeClose();
        checkHalfPress();
        System.out.println("PASS: "+cases+" focus mode, lens limit and readback checks");
    }
}"""
with tempfile.TemporaryDirectory() as tmp:
    files=[ROOT/'app/src/com/filmsim/cn/FocusModes.java']
    for name, code in [('Camera', CAMERA), ('CameraEx',SONY), ('CheckFocus',TEST)]:
        fn=Path(tmp)/(name+'.java')
        fn.write_text(code,encoding='utf-8')
        files.append(fn)
    sp.run(['javac','-encoding','UTF-8','-d',tmp,*files],check=True)
    sp.run(['java','-cp',tmp,'com.filmsim.cn.CheckFocus'],check=True)

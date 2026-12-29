"""Exercise the actual playback guards against a throwaway fake card. Never open USB or the user's DCIM."""
from pathlib import Path
import tempfile
import subprocess as sp

src = Path(__file__).resolve().parents[2] / "app/src/com/filmsim/cn"
with tempfile.TemporaryDirectory() as tmp:
    d = Path(tmp)
    test = d / "ReviewTest.java"
    test.write_text(r'''package com.filmsim.cn;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import com.filmsim.cn.PlaybackFiles.Target;
import com.filmsim.cn.PlaybackFiles.Confirmation;

public class ReviewTest {
    static int checks;
    static void expect(boolean value) {
        if (!value) throw new AssertionError("playback check " + (checks + 1));
        checks++;
    }
    static File write(File d, String name, int value) throws IOException {
        d.mkdirs();
        return Files.write(new File(d, name).toPath(), new byte[]{(byte)value}).toFile();
    }
    public static void main(String[] args) throws Exception {
        expect(PlaybackFiles.previewSampleSize(6000, 4000, 640) == 8);
        expect(PlaybackFiles.previewSampleSize(4000, 6000, 640) == 8);
        expect(PlaybackFiles.previewSampleSize(600, 12000, 800) == 8);
        expect(PlaybackFiles.previewSampleSize(1279, 640, 640) == 1);
        expect(PlaybackFiles.previewSampleSize(1280, 640, 640) == 2);
        expect(PlaybackFiles.previewSampleSize(420, 560, 640) == 1);
        try {
            PlaybackFiles.previewSampleSize(6000, -1, 640);
            throw new AssertionError("invalid image dimensions accepted");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
        File card = new File(args[0]);
        File d = new File(card, "DCIM/100MSDCF");
        File dev = new File(card, "FILMSIMC/DEV");
        File jpg = write(d, "DSC00001.JPG", 1);
        File old = write(dev, "DV00001.JPG", 2);
        File recent = write(dev, "D300001.JPG", 3);
        File other = write(dev, "DV00002.JPG", 4);
        File english = write(new File(card,"FILMSIM/DEV"), "DV00001.JPG", 5);
        File backup = write(new File(card,"DCIM/101MSDCF"), jpg.getName(), 6);
        expect(PlaybackFiles.find(card,null,jpg.getName()) == null);
        expect(jpg.equals(PlaybackFiles.find(card,"100MSDCF",jpg.getName())));
        expect(PlaybackFiles.find(card,"100MSDCF","../100MSDCF/DSC00001.JPG") == null);
        expect(PlaybackFiles.find(card,null,"..") == null);
        expect(new Target(card,jpg,jpg).valid());
        expect(!new Target(card,jpg,jpg).deleteCopy());
        expect(!new Target(card,jpg,other).deleteCopy());
        expect(!new Target(card,jpg,english).deleteCopy());
        expect(!new Target(card,jpg,backup).deleteCopy());
        File raw = write(d,"DSC00001.ARW", 7);
        expect(!new Target(card,jpg,jpg).valid());
        expect(!new Target(card,raw,raw).valid());
        expect(PlaybackFiles.jpegIfPaired(raw).equals(jpg));
        expect(new PlaybackFiles(card).newestCopy(jpg).equals(recent));
        expect(new PlaybackFiles(card).label(jpg,old) == null);
        PlaybackFiles.record(jpg, recent, "理光 GR 正片 100%");
        PlaybackFiles index = new PlaybackFiles(card);
        expect("理光 GR 正片 100%".equals(index.label(jpg,recent)));
        expect(index.label(backup,recent) == null);
        expect(!recent.equals(index.newestCopy(backup)));
        Target displayed = new Target(card,jpg,recent);
        Confirmation confirm = new Confirmation(displayed);
        expect(!confirm.accepts(displayed));
        confirm.selected = true;
        expect(!confirm.accepts(new Target(card,jpg,recent)));
        expect(!confirm.accepts(new Target(card,jpg,jpg)));
        expect(confirm.accepts(displayed));
        expect(displayed.deleteCopy() && !recent.exists());
        expect(!displayed.deleteCopy());
        expect(index.newestCopy(jpg).equals(old));
        File link = new File(dev, "D400001.JPG");
        Files.createSymbolicLink(link.toPath(), jpg.toPath());
        expect(!new Target(card,jpg,link).deleteCopy());
        expect(link.exists());
        Target stale = new Target(card,jpg,old);
        Files.write(old.toPath(), new byte[]{2, 2});
        expect(!stale.valid() && !stale.deleteCopy());
        expect(Arrays.equals(Files.readAllBytes(jpg.toPath()),new byte[]{1}));
        expect(raw.exists() && other.exists() && english.exists() && backup.exists() && old.exists());
        System.out.println("PASS: " + checks + " playback checks on a temporary card");
    }
}''', encoding="utf-8")
    sp.run(["javac", "-encoding", "UTF-8", "-d", tmp, src / "PlaybackFiles.java", test], check=True)
    sp.run(["java","-cp",tmp,"com.filmsim.cn.ReviewTest",str(d / 'card')], check=True)

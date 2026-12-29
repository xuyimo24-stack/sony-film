package com.filmsim.cn;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Card paths and immutable snapshots. Never unlink a DCIM file through the filesystem. */
final class PlaybackFiles {
    static final String SLOTS = "V23456789ABCDEFGHJKLMNPQRSTUWXYZ";

    /** Android's JPEG decoder rounds the sample factor down to a power of two. */
    static int previewSampleSize(int width, int height, int target) {
        if (width <= 0 || height <= 0 || target <= 0) throw new IllegalArgumentException("Invalid preview size");
        int edge = Math.max(width, height);
        int sample = 1;
        while (edge / sample / 2 >= target) sample *= 2;
        return sample;
    }

    static String outName(String photo, char slot) {
        StringBuilder digits = new StringBuilder();
        for (char c : photo.toCharArray()) {
            if (c == '.') break;
            if (c >= '0' && c <= '9') digits.append(c);
        }
        String d = digits.length() > 6 ? digits.substring(digits.length() - 6) : digits.toString();
        return "D" + slot + (d.length() > 0 ? d : "0");
    }

    private static boolean photoName(String name) {
        return name != null && name.matches("(?i)[a-z0-9_]{4,8}\\.(JPG|ARW)");
    }

    /** No arbitrary first match when folders reuse the same file number. */
    static File find(File card, String dirName, String name) {
        if (!photoName(name)) return null;
        File dcim = new File(card, "DCIM");
        File match = null;
        if (dirName != null && dirName.matches("[0-9]{3}[a-zA-Z0-9_]{5}")) {
            File candidate = new File(new File(dcim, dirName), name);
            if (candidate.isFile()) match = candidate;
        } else {
            File[] dirs = dcim.listFiles();
            if (dirs == null) return null;
            for (File dir : dirs) {
                File candidate = new File(dir, name);
                if (!candidate.isFile()) continue;
                if (match != null) return null;
                match = candidate;
            }
        }
        return match;
    }

    static File jpegIfPaired(File original) {
        if (original == null || !original.getName().toUpperCase(Locale.US).endsWith(".ARW")) return original;
        String name = original.getName();
        File jpg = new File(original.getParentFile(), name.substring(0, name.length() - 4) + ".JPG");
        return jpg.isFile() ? jpg : original;
    }

    static final class Target {
        final File file;
        final boolean copy;
        private final File card, source;
        private final long size, modified;

        Target(File card, File source, File shown) {
            this.card = card;
            this.source = source;
            file = shown;
            copy = !file.equals(source);
            size = file.length();
            modified = file.lastModified();
        }

        /** Re-check at confirmation. Especially important after a card change or a reused slot. */
        boolean valid() {
            try {
                if (size <= 0 || modified <= 0 || !file.isFile() || !file.canWrite()
                        || file.length() != size || file.lastModified() != modified) return false;
                File dir = source.getParentFile();
                if (!photoName(source.getName()) || !dir.getName().matches("[0-9]{3}[a-zA-Z0-9_]{5}")
                        || !new File(card, "DCIM").equals(dir.getParentFile())) return false;
                String relative = copy ? "FILMSIMC/DEV" : "DCIM/" + dir.getName();
                File expected = new File(new File(card.getCanonicalFile(), relative), file.getName());
                if (!file.getCanonicalFile().equals(expected)) return false;
                if (copy) {
                    String n = file.getName();
                    return n.length() > 2 && SLOTS.indexOf(n.charAt(1)) >= 0
                            && n.equals(outName(source.getName(), n.charAt(1)) + ".JPG");
                }
                // RAW + JPEG share an index entry. Do not ask the camera to remove a pair.
                String base = file.getName().substring(0, file.getName().length() - 4);
                String[] names = dir.list();
                if (names == null) return false;
                for (String n : names) {
                    if (!n.equalsIgnoreCase(file.getName()) && n.regionMatches(true, 0, base + ".", 0, base.length() + 1))
                        return false;
                }
                return true;
            } catch (Exception unavailable) {
                return false;
            }
        }

        boolean deleteCopy() {
            return copy && valid() && file.delete();
        }
    }

    /** Selection is never carried to the next file, and Enter alone can never arm deletion. */
    static final class Confirmation {
        final Target target;
        boolean selected;
        Confirmation(Target shown) { target = shown; }
        boolean accepts(Target shown) { return selected && target == shown && target.valid(); }
    }

    /** Copies keep their own look. A lookup by number alone could mislabel a reused filename. */
    private final Map<String, String[]> records = new HashMap<String, String[]>();
    private final File dev;
    PlaybackFiles(File card) {
        File folder = new File(card, "FILMSIMC");
        dev = new File(folder, "DEV");
        try {
            BufferedReader reader = new BufferedReader(new FileReader(new File(folder, "COPIES.TXT")));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] p = line.split("\t");
                    if (p.length == 4) records.put(p[0], p);
                }
            } finally { reader.close(); }
        } catch (IOException ignored) { }
    }

    static String stamp(File f) {
        return f.getParentFile().getName() + "/" + f.getName() + "/" + f.length() + "/" + f.lastModified();
    }

    static void record(File source, File copy, String label) throws IOException {
        File log = new File(copy.getParentFile().getParentFile(), "COPIES.TXT");
        FileWriter w = new FileWriter(log, true);
        try {
            w.write(copy.getName() + "\t" + stamp(copy) + "\t" + stamp(source) + "\t"
                    + label.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ') + "\n");
        } finally { w.close(); }
    }

    String label(File source, File copy) {
        String[] p = records.get(copy.getName());
        return p != null && p[1].equals(stamp(copy)) && p[2].equals(stamp(source)) ? p[3] : null;
    }

    File newestCopy(File source) {
        if (source == null) return null;
        File best = null;
        String origin = stamp(source);
        for (int i = 0; i < SLOTS.length(); i++) {
            File f = new File(dev, outName(source.getName(), SLOTS.charAt(i)) + ".JPG");
            if (!f.isFile() || f.length() == 0) continue;
            String[] p = records.get(f.getName());
            if (p != null && (!origin.equals(p[2]) || !stamp(f).equals(p[1]))) continue;
            if (best == null || f.lastModified() >= best.lastModified()) best = f;
        }
        return best;
    }
}

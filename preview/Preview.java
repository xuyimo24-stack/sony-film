package com.filmsim.cn;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** Desktop only. Draw the app's actual overlay over a photo transformed by FilmLook. */
public final class Preview {
    private static final Path ASSETS = Path.of("../app/assets");
    private static final int COUNT = 376, FIRST_STYLE = 359, FIRST_GR = 366;
    private static final int W = 960, H = 640, STRENGTH = 75;
    private static final String CHOICE = "X-Trans Classic Neg";
    private static final Map<String,List<String>> groups = new LinkedHashMap<>();
    private static final Map<String,String> fit = new HashMap<>();
    private static Font font;
    private static final int[][] sizes = {
        {480, 320}, {640, 360}, {640, 426}, {640, 480},
        {720, 480}, {800, 480}, {960, 640}, {1024, 768}
    };

    private record Ink(String label, Rectangle2D box) {}
    private record Metric(float width, Rectangle2D ink) {}

    // Use measured glyph ink, not nominal font ascent, to check collisions.
    private static final class Pen implements FinderLayout.Pen {
        private final Graphics2D g;
        private final int w, h;
        private final float scale;
        private final List<Ink> line = new ArrayList<>();
        private final Map<Float,Font> fonts = new HashMap<>();
        private final Map<Float,Map<String,Metric>> cache = new HashMap<>();

        Pen(int w, int h, BufferedImage render) {
            this.w = w;
            this.h = h;
            g = render != null ? render.createGraphics() : null;
            if (g != null) {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            }
            scale = Math.min(w / 640f, h / 340f);
        }

        private Font at(float size) {
            return fonts.computeIfAbsent(size, p -> font.deriveFont(p * scale));
        }

        private Metric metrics(String s, float size) {
            return cache.computeIfAbsent(size, p -> new HashMap<>()).computeIfAbsent(s, t -> {
                Font f = at(size);
                FontRenderContext frc = g == null ? new FontRenderContext(null, true, true) : g.getFontRenderContext();
                int missing = f.canDisplayUpTo(t);
                if (missing >= 0)
                    throw new AssertionError("Missing glyph " + t.charAt(missing) + " in " + t);
                return new Metric((float) f.getStringBounds(t, frc).getWidth(),
                        f.createGlyphVector(frc, t).getVisualBounds());
            });
        }

        public float measure(String s, float size) {
            return metrics(s, size).width() / scale;
        }

        private void check(String s, Rectangle2D box) {
            if (box.getMinX() < -.01 || box.getMinY() < -.01 ||
                    box.getMaxX() > w + .01 || box.getMaxY() > h + .01)
                throw new AssertionError(w + "x" + h + ": out of bounds " + s + " " + box);
            for (Ink previous : line) {
                if (box.intersects(previous.box()))
                    throw new AssertionError(w + "x" + h + ": collision " + previous.label() + " & " + s);
            }
            line.add(new Ink(s, box));
        }

        public void write(int colour, String s, float x, float centreY, float size) {
            if (s.endsWith("…")) throw new AssertionError("Unexpected clipping: " + s);
            float px = x * scale, py = (centreY + .36f * size) * scale;
            Rectangle2D ink = metrics(s, size).ink();
            check(s, new Rectangle2D.Double(px + ink.getX(), py + ink.getY(), ink.getWidth(), ink.getHeight()));
            if (g == null) return;
            g.setFont(at(size));
            g.setColor(new Color(colour, true));
            g.drawString(s, px, py);
        }

        public void rect(int colour, float x, float y, float rw, float rh) {
            Rectangle2D area = new Rectangle2D.Float(x * scale, y * scale, rw * scale, rh * scale);
            // Only the full track counts as an obstacle; its foreground fill intentionally overlaps it.
            if (rh == 4 && (colour >>> 24) != 255) check("strength track", area);
            if (g == null) return;
            g.setColor(new Color(colour, true));
            g.fill(area);
        }

        void draw(FinderLayout ui) {
            line.clear();
            ui.draw(this, w / scale, h / scale);
        }
    }

    static FinderLayout frame(String group, String original, int selection) {
        return frame(group, original, selection, false);
    }
    static FinderLayout frame(String group, String original, int selection, boolean compact) {
        return frame(group, original, selection, compact, STRENGTH);
    }

    static FinderLayout frame(String group, String original, int selection, boolean compact, int strength) {
        FinderLayout ui = new FinderLayout();
        ui.brand = FilmNames.brand(group);
        ui.title = FilmNames.film(original);
        ui.strength = strength + "%";
        ui.exposure = new String[]{"A", "1/250", "F2.8", "ISO 400", "AWB", "+0.3 EV"};
        if (selection == -2) {
            ui.playback = true;
            ui.brand = "预览    " + ui.brand;
            ui.playLine = "DSC00428.JPG    1/250   ISO 400   ";
            ui.playKeys = compact ? "上下换胶片    DISP 对比    Fn 调强度    中心键另存" : "上下换胶片    C1 对比    C2 强度    中心键另存    Fn 菜单";
            ui.playCount = "8/24";
        } else if (selection >= 0) {
            List<String> items = groups.get(group);
            String bi = (new ArrayList<>(groups.keySet()).indexOf(group) + 1) + "/" + groups.size();
            String fi = (items.indexOf(original) + 1) + "/" + items.size();
            String[] labels = {"系列", "胶片", "强度", "对焦模式", "白平衡", "色温", "动态范围", "光晕", "颗粒",
                    "漏光", "保存尺寸", "前拨轮", "后拨轮", "RAW 格式"};
            String[] values = {ui.brand, ui.title, ui.strength, "AF-S    单次对焦", "荧光灯 暖白", "转动转盘启用", "等级 5",
                    "关", "自动    适中", "开    每张随机", "大    JPEG 原宽 1/2", "默认    ISO",
                    "默认    S/M 快门    P/A 曝光补偿", "未压缩"};
            String[] details = new String[labels.length];
            details[0] = bi; details[1] = fi; details[2] = selection == 2 ? fit.get(group + "/" + original) : compact ? "" : "C1 对比";
            String credit = group.equals("Develop") ? "Develop 源自 Andrea Volpato 的 spektrafilm   CC BY-SA 4.0"
                    : group.equals("Spektrafilm") ? "源自 Andrea Volpato 的 spektrafilm   CC BY-SA 4.0" : "";
            String keys = "上下选项    左右调整";
            if (!compact && selection <= 1) keys += "    C2 收藏";
            if (selection == 1) keys = compact ? "左右换胶片    中心键取消收藏    删除键关闭胶片" : "左右换胶片    C2 收藏    删除键关闭胶片";
            if (selection == 2) keys += "    每次 5%";
            if (selection == 3) keys = "左右切换    拍静物";
            if (selection == 5) keys += "    每次 100 K";
            if (selection >= 7 && selection <= 10) keys = "开启后会另存一张";
            if (selection == 8) keys = "按胶片感光度自动选择颗粒";
            ui.menu(labels, values, details, selection, strength, keys + (compact ? "    MENU 收起" : "    Fn 收起"), credit);
        }
        return ui;
    }

    private static FinderLayout review(String group, String film, boolean compact, boolean copy, boolean confirm) {
        FinderLayout ui = new FinderLayout();
        ui.playback = true;
        ui.brand = "";
        ui.title = FilmNames.brand(group) + "  " + FilmNames.film(film) + "  100%";
        String name = copy ? "DV00428.JPG" : "DSC00428.JPG";
        ui.playLine = name + "    1/250   ISO 400";
        ui.playKeys = "左右翻页    上下试色    " + (compact ? "DISP" : "C1")
                + " 对比    " + (compact ? "删除键删除" : "C4 删除");
        ui.playCount = "8/24";
        if (confirm) {
            ui.deleteName = name;
        }
        return ui;
    }

    static BufferedImage photo(Path sample, Path lut, int strength) throws IOException {
        BufferedImage src = ImageIO.read(sample.toFile());
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(lut)))) {
            if (in.readInt() != 1) throw new IOException("Unexpected profile schema");
            int[] curve = new int[1024], matrix = new int[9];
            for (int i = 0; i < curve.length; i++) curve[i] = in.readInt();
            for (int i = 0; i < matrix.length; i++) matrix[i] = in.readInt();
            int w = src.getWidth(), h = src.getHeight();
            int[] rgb = src.getRGB(0, 0, w, h, null, 0, w);
            FilmLook look = new FilmLook(curve, matrix, strength);
            if (look.isIdentity()) throw new AssertionError("Test photo requires a non-neutral film");
            look.apply(rgb, 0, rgb.length);
            src.setRGB(0, 0, w, h, rgb, 0, w);
        }
        return src;
    }

    /** Repeat the same pixels at 1:1 so tone and colour are the only differences. */
    static void styles(Path sample, Map<String, String> captions, String output,
                       int firstId, int columns, int blocks) throws IOException {
        // Each two-row block starts with the same unmodified reference.
        int blockSize = columns * 2;
        BufferedImage original = ImageIO.read(sample.toFile());
        int w = original.getWidth(), h = original.getHeight(), gap = 16, outside = 24, strip = 60;
        BufferedImage out = new BufferedImage(2 * outside + columns * w + (columns - 1) * gap,
                2 * outside + 2 * blocks * (h + strip), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x151515));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(new Color(0xf6f6f5));
        Set<Integer> outputs = new HashSet<>();
        int nextId = firstId;
        for (int i = 0; i < blocks * blockSize; i++) {
            boolean reference = i % blockSize == 0;
            String file = reference ? null : nextId++ + ".bin";
            String label = reference ? "原色" : captions.get(file);
            if (label == null || font.canDisplayUpTo(label) >= 0)
                throw new AssertionError("Invalid style label " + file + ": " + label);
            BufferedImage rgb = reference ? original : photo(sample, ASSETS.resolve("films").resolve(file), 100);
            if ((!reference || i == 0) && !outputs.add(java.util.Arrays.hashCode(rgb.getRGB(0, 0, w, h, null, 0, w))))
                throw new AssertionError("Indistinguishable preview: " + label);
            int x = outside + i % columns * (w + gap), y = outside + i / columns * (h + strip);
            g.drawImage(rgb, x, y, null);
            float pt = 27;
            while (font.deriveFont(pt).getStringBounds(label, g.getFontRenderContext()).getWidth() > w) pt--;
            if (pt < 19) throw new AssertionError("Label too long: " + label);
            g.setFont(font.deriveFont(pt));
            g.drawString(label, x, y + h + 35);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(output));
        System.out.println("PASS: " + output + " from " + sample.getFileName() + ", original + "
                + (outputs.size() - 1) + " distinct looks at 100%.");
    }

    private static BufferedImage render(BufferedImage photo, FinderLayout ui, String name) throws IOException {
        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double zoom = Math.max((double)W / photo.getWidth(), (double)H / photo.getHeight());
        int rw = (int)Math.round(zoom * photo.getWidth()), rh = (int)Math.round(zoom * photo.getHeight());
        g.drawImage(photo, (W - rw) / 2, (H - rh) / 2, rw, rh, null);
        g.dispose();
        Pen renderer = new Pen(W, H, out);
        renderer.draw(ui);
        renderer.g.dispose();
        ImageIO.write(out, "png", new File(name + ".png"));
        return out;
    }

    public static void main(String[] args) throws Exception {
        Path ttf = ASSETS.resolve("FinderSC.ttf");
        font = Font.createFont(Font.TRUETYPE_FONT, ttf.toFile());
        System.out.println("Font: " + font.getName() + " (embedded)");
        List<String> rows = Files.readAllLines(ASSETS.resolve("films.txt"));
        if (rows.size() != COUNT) throw new AssertionError("Expected " + COUNT + " films");
        Map<String,String> captions = new HashMap<>();
        Path lut = null;
        for (String row : rows) {
            String[] fields = row.split("\\|");
            String caption = FilmNames.brand(fields[2]) + "  " + FilmNames.film(fields[1]);
            if (captions.put(fields[0], caption) != null || Files.size(ASSETS.resolve("films").resolve(fields[0])) != 4136)
                throw new AssertionError("Missing, duplicated or invalid asset " + fields[0]);
            groups.computeIfAbsent(fields[2], k -> new ArrayList<>()).add(fields[1]);
            float error = Float.parseFloat(fields[4]);
            fit.put(fields[2] + "/" + fields[1], error < 0 ? "直接调色" : error < 4 ? "拟合度高"
                    : error < 10 ? "拟合度中" : "拟合度低");
            if (fields[1].equals(CHOICE)) lut = ASSETS.resolve("films").resolve(fields[0]);
        }
        if (!new ArrayList<>(groups.keySet()).subList(0, 4).equals(List.of("Fujifilm", "Hasselblad", "Leica", "Ricoh")))
            throw new AssertionError("Unexpected series order");
        List<String> fuji = groups.get("Fujifilm");
        if (fuji.size() != 63 || !fuji.subList(0, 3).stream().map(FilmNames::film).toList().equals(
                List.of("NC 经典负片", "CC 经典正片", "NN 怀旧负片")))
            throw new AssertionError("Unexpected Fujifilm order or labels");
        List<String> gr = groups.get("Ricoh");
        List<String> names = List.of("正片", "负片", "高反差黑白", "电影黄", "电影绿",
                "漂白旁路", "复古", "交叉冲洗", "柔调黑白", "硬调黑白");
        if (!gr.stream().map(FilmNames::film).toList().equals(names))
            throw new AssertionError("Unexpected Ricoh order or labels");
        for (int i = 0; i < names.size(); i++) {
            String file = (FIRST_GR + i) + ".bin";
            if (!("理光 GR  " + names.get(i)).equals(captions.get(file)))
                throw new AssertionError("Unexpected Ricoh asset: " + file);
        }
        styles(Path.of("chelsea.png"), captions, "styles.png", FIRST_STYLE, 4, 1);
        styles(Path.of("chelsea.png"), captions, "ricoh.png", FIRST_GR, 3, 2);
        Path sample = Path.of(args.length == 0 ? "coffee.png" : args[0]);
        System.out.println("Sample: " + sample.getFileName() + ", " + lut + " at " + STRENGTH + "%");
        BufferedImage positive = photo(sample, ASSETS.resolve("films").resolve(FIRST_GR + ".bin"), 100);
        render(positive, frame("Ricoh", gr.get(0), 1, false, 100), "ricoh-fn");
        render(positive, review("Ricoh", gr.get(0), false, true, false), "playback-copy");
        render(positive, review("Ricoh", gr.get(0), false, true, true), "delete-confirm");
        BufferedImage photo = photo(sample, lut, STRENGTH);
        BufferedImage live = render(photo, frame("Fujifilm", CHOICE, -1), "live");
        BufferedImage fn = render(photo, frame("Fujifilm", CHOICE, 1), "fn");
        render(photo, frame("Fujifilm", CHOICE, -2), "darkroom");
        render(photo, frame("Fujifilm", CHOICE, 1, true), "compact");
        BufferedImage pair = new BufferedImage(2 * W + 12, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = pair.createGraphics();
        g.drawImage(live, 0, 0, null); g.drawImage(fn, W + 12, 0, null);
        g.dispose();
        ImageIO.write(pair, "png", new File("live-fn.png"));
        render(photo, frame("Fujifilm", CHOICE, 3), "focus");
        render(photo, frame("Fujifilm", CHOICE, 4), "white-balance");
        int checked = 0;
        for (int[] size : sizes) {
            Pen pen = new Pen(size[0], size[1], null);
            for (Map.Entry<String,List<String>> group : groups.entrySet()) {
                for (String film : group.getValue()) {
                    for (int scene = -2; scene <= 13; scene++) {
                        pen.draw(frame(group.getKey(), film, scene));
                        pen.draw(frame(group.getKey(), film, scene, true));
                        checked += 2;
                    }
                    for (boolean compact : new boolean[]{false, true}) {
                        for (boolean copy : new boolean[]{false, true}) {
                            pen.draw(review(group.getKey(), film, compact, copy, false));
                            FinderLayout dialog = review(group.getKey(), film, compact, copy, true);
                            pen.draw(dialog);
                            dialog.deleteSelected = true;
                            pen.draw(dialog);
                            dialog.deleting = true;
                            pen.draw(dialog);
                            checked += 4;
                        }
                    }
                }
            }
        }
        System.out.println("PASS: " + checked + " layouts, " + rows.size() + " films, " + sizes.length
                + " sizes, two control schemes, live / darkroom / Fn selections 1-14 / file playback"
                + " / cancel or confirm deletion / busy. No clipped or overlapping text.");
    }
}

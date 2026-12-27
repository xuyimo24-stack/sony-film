package com.filmsim.cn;

/**
 * 2026-12-27, Film Sim CN. One set of drawing commands for both the camera
 * overlay and the desktop layout tests. Sizes are in a 640-wide design space.
 */
final class FinderLayout {
    interface Pen {
        void rect(int colour, float x, float y, float w, float h);
        float measure(String text, float size);
        void write(int colour, String text, float x, float centreY, float size);
    }

    static final int WHITE = 0xffffffff, GREY = 0xffd0d5db, ORANGE = 0xffff9b42;
    static final int INK = 0xff17120d, PANEL = 0xdc101316, BAR = 0xc0101316;
    static final int SIDE = 16;
    boolean visible = true, recording, playback;
    String status = "", brand = "", title = "", strength = "";
    String[] exposure = new String[0];
    String playLine = "", playKeys = "", playCount = "", message = "";
    String[] labels, values, details;
    String hints = "", credit = "";
    int selected;
    int intensity = -1;

    void menu(String[] names, String[] options, String[] notes, int row,
              int amount, String keys, String source) {
        labels = names;
        values = options;
        details = notes;
        selected = row;
        intensity = amount;
        hints = keys;
        credit = source;
    }

    void dismiss() {
        labels = values = details = null;
        credit = "";
    }

    /** Long user LUT names alone may require truncation. Never wrap an exposure or counter. */
    private static void fit(Pen pen, int colour, String text, float x, float centre,
                            float width, float size, boolean right) {
        if (text == null || text.length() == 0 || width < 4) return;
        float span = pen.measure(text, size);
        while (span > width && size > 15) span = pen.measure(text, --size);
        if (span > width) {
            int n = text.length();
            while (n > 0 && pen.measure(text.substring(0, n) + "…", size) > width) n--;
            text = text.substring(0, n) + "…";
            span = pen.measure(text, size);
            if (span > width) return;
        }
        pen.write(colour, text, right ? x + width - span : x, centre, size);
    }

    private static float right(Pen pen, int colour, String text, float end, float centre, float size) {
        if (text == null || text.length() == 0) return end;
        float start = end - pen.measure(text, size);
        pen.write(colour, text, start, centre, size);
        return start - 16;
    }

    private static float left(Pen pen, int colour, String text, float start, float centre, float size) {
        if (text == null || text.length() == 0) return start;
        pen.write(colour, text, start, centre, size);
        return start + pen.measure(text, size) + 14;
    }

    void draw(Pen pen, float width, float height) {
        boolean menu = labels != null;
        // On playback and in the Fn panel, avoid repeating the film and the exposure.
        boolean showName = (visible || playback) && (!menu || selected > 2);
        boolean top = showName || status.length() != 0 || (menu && credit.length() != 0);
        if (top) {
            pen.rect(BAR, 0, 0, width, 36);
            float start = left(pen, recording ? 0xffff7266 : WHITE, status, SIDE, 18, 18);
            if (showName) {
                float end = right(pen, ORANGE, strength, width - SIDE, 18, 20);
                start = left(pen, GREY, brand, start, 18, 18);
                fit(pen, WHITE, title, start, 18, end - start, 21, false);
            } else if (menu) {
                fit(pen, GREY, credit, start, 18, width - SIDE - start, 16, false);
            }
        }
        if (menu) drawMenu(pen, width, height);
        else if (playback) {
            pen.rect(PANEL, 0, height - 62, width, 62);
            float end = right(pen, ORANGE, playCount, width - SIDE, height - 45, 17);
            fit(pen, WHITE, playLine, SIDE, height - 45, end - SIDE, 18, false);
            fit(pen, GREY, playKeys, SIDE, height - 16, width - 2 * SIDE, 17, false);
        } else if (visible && exposure.length > 0) {
            pen.rect(BAR, 0, height - 36, width, 36);
            float size = 20, len;
            do {
                len = 0;
                for (String v : exposure) len += pen.measure(v, size);
                if (len + (exposure.length - 1) * 9 <= width - 2 * SIDE || size <= 13) break;
                size--;
            } while (true);
            float x = SIDE;
            float gap = (width - 2 * SIDE - len) / Math.max(1, exposure.length - 1);
            for (int i = 0; i < exposure.length; i++) {
                pen.write(i == 0 ? ORANGE : WHITE, exposure[i], x, height - 18, size);
                x += pen.measure(exposure[i], size) + gap;
            }
        }
        if (message.length() > 0) {
            float y = top ? 65 : 29;
            float span = Math.min(pen.measure(message, 18) + 26, width - 2 * SIDE);
            float x = (width - span) / 2;
            pen.rect(0xed101316, x, y - 17, span, 34);
            fit(pen, WHITE, message, x + 13, y, span - 26, 18, false);
        }
    }

    private void drawMenu(Pen pen, float w, float h) {
        int count = labels.length;
        // Keep film group, name and intensity together. Vertical scrolling starts with WB.
        int first = selected < 3 ? 0 : Math.min(selected - 1, count - 3);
        float row = Math.min(36, Math.max(30, Math.round(h * .081f)));
        float base = h - 32 - row * 3;
        pen.rect(PANEL, 0, base, w, row * 3);
        for (int i = first; i < first + 3; i++) {
            boolean active = selected == i;
            float t = base + (i - first) * row, mid = t + row / 2;
            if (active) pen.rect(ORANGE, 0, t, w, row);
            int c = active ? INK : WHITE;
            int muted = active ? INK : GREY;
            fit(pen, muted, labels[i], SIDE, mid, 116, 18, false);
            float end = right(pen, muted, details[i], w - SIDE, mid, 16);
            if (i == 2 && intensity >= 0) {
                float start = 228, total = Math.min(224, end - start);
                pen.rect(active ? 0x55472b0c : 0x66ffffff, start, mid - 2, total, 4);
                pen.rect(active ? INK : ORANGE, start, mid - 2, total * intensity / 100f, 4);
            }
            fit(pen, c, values[i], 144, mid, end - 144, active ? 21 : 19, false);
        }
        pen.rect(0xf5101316, 0, h - 32, w, 32);
        float end = right(pen, GREY, (selected + 1) + "/" + count, w - SIDE, h - 16, 16);
        fit(pen, WHITE, hints, SIDE, h - 16, end - SIDE, 16, false);
    }
}

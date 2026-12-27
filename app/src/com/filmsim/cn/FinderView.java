package com.filmsim.cn;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/** Old Scalar overlay. No bitmap buffers, additional surfaces, animation or background drawing. */
public final class FinderView extends View implements FinderLayout.Pen {
    final FinderLayout ui = new FinderLayout();
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint fill = new Paint();
    private Canvas canvas;

    public FinderView(Context context, AttributeSet attrs) {
        super(context, attrs);
        try {
            text.setTypeface(Typeface.createFromAsset(context.getAssets(), "FinderSC.ttf"));
        } catch (RuntimeException fallback) {
            text.setTypeface(Typeface.DEFAULT);
        }
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (getWidth() == 0 || getHeight() == 0) return;
        float scale = Math.min(getWidth() / 640f, getHeight() / 340f);
        canvas = c;
        int restore = c.save();
        try {
            c.scale(scale, scale);
            ui.draw(this, getWidth() / scale, getHeight() / scale);
        } finally {
            c.restoreToCount(restore);
            canvas = null;
        }
    }

    public void rect(int colour, float x, float y, float w, float h) {
        fill.setColor(colour);
        canvas.drawRect(x, y, x + w, y + h, fill);
    }

    public float measure(String s, float size) {
        text.setTextSize(size);
        return text.measureText(s);
    }

    public void write(int colour, String s, float x, float centreY, float size) {
        text.setColor(colour);
        text.setTextSize(size);
        canvas.drawText(s, x, centreY + .36f * size, text);
    }
}

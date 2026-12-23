package de.entenmedia.kochbuch;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/**
 * Writes A4 pages and breaks them when they are full. Without a document it only
 * counts pages, which is used to fill the table of contents.
 */
public final class PageWriter {
    public static final int WIDTH = 595;
    public static final int HEIGHT = 842;
    public static final int LEFT = 48;
    public static final int RIGHT = WIDTH - 48;
    public static final int TOP = 42;
    public static final int BOTTOM = HEIGHT - 58;

    private final PdfDocument document;
    private PdfDocument.Page page;
    private final String footer;
    public Canvas canvas;
    public int pageNumber = 0;
    public float y = TOP;

    public PageWriter(PdfDocument document, String footer) {
        this.document = document;
        this.footer = footer;
    }

    public static TextPaint paint(float size, int color, boolean bold, boolean serif) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(Typeface.create(serif ? Typeface.SERIF : Typeface.SANS_SERIF,
                bold ? Typeface.BOLD : Typeface.NORMAL));
        return p;
    }

    public void newPage() {
        finishPage();
        pageNumber++;
        y = TOP;
        if (document != null) {
            page = document.startPage(new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, pageNumber).create());
            canvas = page.getCanvas();
        }
    }

    public void finishPage() {
        if (page == null) return;
        TextPaint p = paint(10, 0xFF666666, false, false);
        canvas.drawText(footer, LEFT, HEIGHT - 30, p);
        String n = String.valueOf(pageNumber);
        canvas.drawText(n, RIGHT - p.measureText(n), HEIGHT - 30, p);
        document.finishPage(page);
        page = null;
        canvas = null;
    }

    /** Starts a new page if the block does not fit. */
    public void need(float height) {
        if (y + height > BOTTOM && y > TOP) newPage();
    }

    public static StaticLayout wrap(CharSequence text, TextPaint p, float width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), p, Math.max(1, (int) width))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0, 1.12f)
                .build();
    }

    /** Draws wrapped text line by line, continuing on the next page. */
    public void text(CharSequence text, TextPaint p, float x, float width) {
        StaticLayout layout = wrap(text, p, width);
        for (int i = 0; i < layout.getLineCount(); i++) {
            float h = layout.getLineBottom(i) - layout.getLineTop(i);
            need(h);
            if (canvas != null) {
                canvas.drawText(text, layout.getLineStart(i), layout.getLineVisibleEnd(i),
                        x, y + layout.getLineBaseline(i) - layout.getLineTop(i), p);
            }
            y += h;
        }
    }

    public void rule(int color, float thickness) {
        need(thickness);
        if (canvas != null) fill(LEFT, y, RIGHT, y + thickness, color);
        y += thickness;
    }

    public void fill(float l, float t, float r, float b, int color) {
        if (canvas == null) return;
        Paint p = new Paint();
        p.setColor(color);
        canvas.drawRect(l, t, r, b, p);
    }
}

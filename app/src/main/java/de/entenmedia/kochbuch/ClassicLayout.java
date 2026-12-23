package de.entenmedia.kochbuch;

import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;

import java.util.ArrayList;
import java.util.List;

/** Layout 1: title, ingredient box, preparation, times, small photo and note. */
public final class ClassicLayout implements BookLayout {
    private static final int TEXT = 0xFF222222;
    private static final int BOX = 0xFFF7F4F5;
    private static final float WIDTH = PageWriter.RIGHT - PageWriter.LEFT;

    @Override
    public String id() {
        return "klassisch";
    }

    @Override
    public String name() {
        return "Layout 1: Klassisch";
    }

    @Override
    public void render(PageWriter w, Book book, Recipe r, boolean withPhoto, Bitmap photo) {
        w.newPage();
        int accent = book.accent;
        TextPaint body = PageWriter.paint(11.5f, TEXT, false, false);
        TextPaint label = PageWriter.paint(11.5f, accent, true, false);
        TextPaint heading = PageWriter.paint(16, TEXT, true, true);

        // Header: always the same three rows, the title always on one line.
        String category = r.categories.isEmpty() ? " " : String.join(", ", r.categories);
        w.text(ellipsize(category, label, WIDTH), label, PageWriter.LEFT, WIDTH);
        TextPaint title = PageWriter.paint(31, TEXT, true, true);
        while (title.measureText(r.displayTitle()) > WIDTH && title.getTextSize() > 16) {
            title.setTextSize(title.getTextSize() - 1);
        }
        if (w.canvas != null) {
            w.canvas.drawText(ellipsize(r.displayTitle(), title, WIDTH), PageWriter.LEFT, w.y + 34, title);
        }
        w.y += 44;
        String servings = r.servings.isEmpty() ? " " : r.servings.matches("\\d+") ? r.servings + " Portionen" : r.servings;
        TextPaint grey = PageWriter.paint(12, 0xFF555555, false, false);
        w.text(ellipsize(servings, grey, WIDTH), grey, PageWriter.LEFT, WIDTH);
        w.y += 10;
        w.rule(accent, 2.2f);
        w.y += 14;

        List<TextBlocks.Group> ingredients = TextBlocks.parse(r.ingredients, false);
        if (!ingredients.isEmpty()) {
            section(w, "Zutaten", heading);
            ingredientBox(w, ingredients, body, label);
            w.y += 14;
        }

        List<TextBlocks.Group> steps = TextBlocks.parse(r.steps, true);
        if (!steps.isEmpty()) {
            section(w, "Zubereitung", heading);
            int number = 1;
            for (TextBlocks.Group g : steps) {
                if (!g.name.isEmpty()) {
                    w.need(34);
                    w.y += 3;
                    w.text(g.name, label, PageWriter.LEFT, WIDTH);
                }
                for (String step : g.lines) {
                    w.need(18);
                    if (w.canvas != null) {
                        String n = number + ".";
                        w.canvas.drawText(n, PageWriter.LEFT, w.y + 11.5f, body);
                    }
                    number++;
                    w.text(step, body, PageWriter.LEFT + 18, WIDTH - 18);
                    w.y += 4;
                }
            }
            w.y += 8;
        }

        times(w, r, accent, body, label);
        photoAndNote(w, r, withPhoto, photo, body);
    }

    private static void section(PageWriter w, String text, TextPaint paint) {
        w.need(48);
        w.text(text, paint, PageWriter.LEFT, WIDTH);
        w.y += 6;
    }

    private void ingredientBox(PageWriter w, List<TextBlocks.Group> groups, TextPaint body, TextPaint label) {
        // One group: items run in three columns. Several groups: one column per group.
        boolean single = groups.size() == 1;
        List<List<String[]>> rows = new ArrayList<>();
        if (single) {
            TextBlocks.Group g = groups.get(0);
            if (!g.name.isEmpty()) rows.add(row(new String[] {g.name, "h"}));
            for (int i = 0; i < g.lines.size(); i += 3) {
                List<String[]> row = new ArrayList<>();
                for (int k = i; k < Math.min(i + 3, g.lines.size()); k++) row.add(new String[] {g.lines.get(k), ""});
                rows.add(row);
            }
        } else {
            for (int i = 0; i < groups.size(); i += 3) {
                List<String[]> row = new ArrayList<>();
                for (int k = i; k < Math.min(i + 3, groups.size()); k++) {
                    TextBlocks.Group g = groups.get(k);
                    row.add(new String[] {g.name + "\n" + String.join("\n", g.lines), "g"});
                }
                rows.add(row);
            }
        }

        float gap = 16;
        float column = (WIDTH - 24 - 2 * gap) / 3;
        for (List<String[]> row : rows) {
            float height = 0;
            for (String[] cell : row) height = Math.max(height, cellHeight(cell, body, label, column));
            height += single ? 3 : 12;
            if (height > PageWriter.BOTTOM - PageWriter.TOP) {
                // Too tall for one page: print the groups below each other.
                for (String[] cell : row) w.text(cell[0], body, PageWriter.LEFT, WIDTH);
                continue;
            }
            w.need(height + 8);
            w.fill(PageWriter.LEFT, w.y, PageWriter.RIGHT, w.y + height + 6, BOX);
            float top = w.y + 6;
            for (int i = 0; i < row.size(); i++) {
                String[] cell = row.get(i);
                float x = PageWriter.LEFT + 12 + i * (column + gap);
                w.y = top;
                if (cell[1].equals("g")) {
                    int cut = cell[0].indexOf('\n');
                    String name = cell[0].substring(0, cut);
                    if (!name.isEmpty()) w.text(name, label, x, column);
                    w.text(cell[0].substring(cut + 1), body, x, column);
                } else {
                    w.text(cell[0], cell[1].equals("h") ? label : body, x, column);
                }
            }
            w.y = top + height;
        }
        w.y += 6;
    }

    private static List<String[]> row(String[] cell) {
        List<String[]> row = new ArrayList<>();
        row.add(cell);
        return row;
    }

    private static float cellHeight(String[] cell, TextPaint body, TextPaint label, float width) {
        if (!cell[1].equals("g")) return PageWriter.wrap(cell[0], cell[1].equals("h") ? label : body, width).getHeight();
        int cut = cell[0].indexOf('\n');
        float h = PageWriter.wrap(cell[0].substring(cut + 1), body, width).getHeight();
        if (cut > 0) h += PageWriter.wrap(cell[0].substring(0, cut), label, width).getHeight();
        return h;
    }

    private void times(PageWriter w, Recipe r, int accent, TextPaint body, TextPaint label) {
        String[][] all = {
                {"Vorbereitung", r.prepTime}, {"Ruhezeit", r.restTime}, {"Backzeit", r.bakeTime},
                {"Kochzeit", r.cookTime}, {"Temperatur", r.temperature}, {"Kühlzeit", r.coolTime}};
        List<String[]> used = new ArrayList<>();
        for (String[] t : all) if (!t[1].trim().isEmpty()) used.add(t);
        if (used.isEmpty()) return;
        float column = WIDTH / 4;
        int rows = (used.size() + 3) / 4;
        float[] heights = new float[rows];
        float total = 0;
        for (int i = 0; i < used.size(); i++) {
            float h = 16 + PageWriter.wrap(used.get(i)[1], body, column - 8).getHeight();
            heights[i / 4] = Math.max(heights[i / 4], h);
        }
        for (float h : heights) total += h + 8;
        w.need(total + 16);
        w.rule(accent, 1.5f);
        w.y += 8;
        for (int row = 0; row < rows; row++) {
            float top = w.y;
            for (int i = row * 4; i < Math.min(used.size(), row * 4 + 4); i++) {
                float x = PageWriter.LEFT + (i % 4) * column;
                w.y = top;
                w.text(used.get(i)[0], label, x, column - 8);
                w.text(used.get(i)[1], body, x, column - 8);
            }
            w.y = top + heights[row] + 8;
        }
        w.rule(accent, 1.5f);
        w.y += 14;
    }

    private void photoAndNote(PageWriter w, Recipe r, boolean withPhoto, Bitmap photo, TextPaint body) {
        String note = r.note.trim().isEmpty() ? "" : "Notiz: " + r.note.trim();
        if (!withPhoto) {
            if (!note.isEmpty()) w.text(note, body, PageWriter.LEFT, WIDTH);
            return;
        }
        float boxW = 165;
        float boxH = 112;
        w.need(boxH);
        // Sit at the bottom of the page.
        float top = Math.max(w.y, PageWriter.BOTTOM - boxH);
        if (w.canvas != null && photo != null) {
            RectF box = new RectF(PageWriter.LEFT, top, PageWriter.LEFT + boxW, top + boxH);
            float scale = Math.max(boxW / photo.getWidth(), boxH / photo.getHeight());
            int sw = Math.round(boxW / scale);
            int sh = Math.round(boxH / scale);
            int sx = (photo.getWidth() - sw) / 2;
            int sy = (photo.getHeight() - sh) / 2;
            Path round = new Path();
            round.addRoundRect(box, 7, 7, Path.Direction.CW);
            w.canvas.save();
            w.canvas.clipPath(round);
            w.canvas.drawBitmap(photo, new Rect(sx, sy, sx + sw, sy + sh), box, new Paint(Paint.FILTER_BITMAP_FLAG));
            w.canvas.restore();
        }
        w.y = top;
        int startPage = w.pageNumber;
        if (!note.isEmpty()) w.text(note, body, PageWriter.LEFT + boxW + 18, WIDTH - boxW - 18);
        if (w.pageNumber == startPage) w.y = Math.max(w.y, top + boxH);
    }

    private static String ellipsize(String s, TextPaint p, float width) {
        return android.text.TextUtils.ellipsize(s, p, width, android.text.TextUtils.TruncateAt.END).toString();
    }
}

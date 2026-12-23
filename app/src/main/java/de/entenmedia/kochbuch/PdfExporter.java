package de.entenmedia.kochbuch;

import android.graphics.Bitmap;
import android.graphics.pdf.PdfDocument;
import android.text.TextPaint;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class PdfExporter {
    private static final int LINE = 20;

    private PdfExporter() { }

    public static void recipe(Store store, Book book, Recipe r, OutputStream out) throws IOException {
        PdfDocument document = new PdfDocument();
        try {
            PageWriter w = new PageWriter(document, book.name);
            render(store, w, book, r);
            w.finishPage();
            document.writeTo(out);
        } finally {
            document.close();
        }
    }

    public static void book(Store store, Book book, OutputStream out) throws IOException {
        List<Recipe> order = book.printOrder();
        BookLayout layout = Layouts.byId(book.layoutId);

        // Count pages first so the table of contents can name them.
        List<Integer> lengths = new ArrayList<>();
        for (Recipe r : order) {
            PageWriter counter = new PageWriter(null, "");
            layout.render(counter, book, r, hasPhoto(store, r), null);
            lengths.add(counter.pageNumber);
        }
        PageWriter counter = new PageWriter(null, "");
        contents(counter, book, order, null);
        int firstRecipePage = 1 + counter.pageNumber + 1;

        List<Integer> starts = new ArrayList<>();
        int next = firstRecipePage;
        for (int length : lengths) {
            starts.add(next);
            next += length;
        }

        PdfDocument document = new PdfDocument();
        try {
            PageWriter w = new PageWriter(document, book.name);
            cover(w, book);
            contents(w, book, order, starts);
            for (Recipe r : order) render(store, w, book, r);
            w.finishPage();
            document.writeTo(out);
        } finally {
            document.close();
        }
    }

    private static boolean hasPhoto(Store store, Recipe r) {
        return r.showPhoto && !r.photo.isEmpty() && store.photoFile(r.photo).isFile();
    }

    private static void render(Store store, PageWriter w, Book book, Recipe r) {
        boolean with = hasPhoto(store, r);
        Bitmap photo = with ? store.photo(r) : null;
        Layouts.byId(book.layoutId).render(w, book, r, with, photo);
    }

    private static void cover(PageWriter w, Book book) {
        w.newPage();
        w.fill(PageWriter.LEFT, 300, PageWriter.RIGHT, 303, book.accent);
        w.y = 325;
        TextPaint title = PageWriter.paint(36, 0xFF222222, true, true);
        w.text(book.name, title, PageWriter.LEFT, PageWriter.RIGHT - PageWriter.LEFT);
        w.y += 16;
        w.fill(PageWriter.LEFT, w.y, PageWriter.RIGHT, w.y + 3, book.accent);
    }

    private static void contents(PageWriter w, Book book, List<Recipe> order, List<Integer> starts) {
        w.newPage();
        w.text("Inhalt", PageWriter.paint(26, 0xFF222222, true, true), PageWriter.LEFT, 400);
        w.y += 12;
        TextPaint head = PageWriter.paint(13, book.accent, true, false);
        TextPaint line = PageWriter.paint(12, 0xFF222222, false, false);
        for (Map.Entry<String, List<Recipe>> group : book.grouped().entrySet()) {
            w.need(3 * LINE);
            w.y += 8;
            w.text(group.getKey(), head, PageWriter.LEFT, 450);
            for (Recipe r : group.getValue()) {
                w.need(LINE);
                if (w.canvas != null && starts != null) {
                    String title = android.text.TextUtils.ellipsize(r.displayTitle(), line, 440,
                            android.text.TextUtils.TruncateAt.END).toString();
                    String number = String.valueOf(starts.get(order.indexOf(r)));
                    w.canvas.drawText(title, PageWriter.LEFT, w.y + 13, line);
                    w.canvas.drawText(number, PageWriter.RIGHT - line.measureText(number), w.y + 13, line);
                }
                w.y += LINE;
            }
        }
    }
}

package de.entenmedia.kochbuch;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Shows the PDF of one recipe or of the whole book and saves it. */
public class PreviewActivity extends Activity {
    private static final int SAVE = 1;

    private File file;
    private PdfRenderer renderer;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Store store = Store.get(this);
        Book book = store.book();
        String id = getIntent().getStringExtra(EditActivity.RECIPE);
        Recipe recipe = id == null ? null : book.find(id);
        String name = (recipe == null ? book.name : recipe.displayTitle())
                .replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        file = new File(getCacheDir(), "vorschau.pdf");

        LinearLayout root = Ui.column(this);
        root.addView(Ui.button(this, "PDF speichern", () -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/pdf");
            i.putExtra(Intent.EXTRA_TITLE, (name.isEmpty() ? "Kochbuch" : name) + ".pdf");
            startActivityForResult(i, SAVE);
        }));
        try {
            try (OutputStream out = new FileOutputStream(file)) {
                if (recipe == null) PdfExporter.book(store, book, out);
                else PdfExporter.recipe(store, book, recipe, out);
            }
            renderer = new PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY));
            ListView pages = new ListView(this);
            pages.setBackgroundColor(Color.LTGRAY);
            pages.setDividerHeight(Ui.dp(this, 8));
            pages.setAdapter(new Pages());
            root.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        } catch (IOException e) {
            Toast.makeText(this, "PDF konnte nicht erstellt werden: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
        Ui.setContent(this, root);
    }

    @Override
    protected void onDestroy() {
        if (renderer != null) renderer.close();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != SAVE || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (InputStream in = new FileInputStream(file);
                OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Datei nicht beschreibbar");
            Store.copy(in, out);
            Toast.makeText(this, "PDF gespeichert.", Toast.LENGTH_SHORT).show();
        } catch (IOException | SecurityException e) {
            Toast.makeText(this, "Fehler: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Renders only the visible pages, so large books need little memory. */
    private final class Pages extends BaseAdapter {
        @Override public int getCount() { return renderer.getPageCount(); }
        @Override public Object getItem(int position) { return position; }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View reuse, ViewGroup parent) {
            ImageView view = reuse instanceof ImageView ? (ImageView) reuse : new ImageView(PreviewActivity.this);
            view.setAdjustViewBounds(true);
            int width = Math.max(1, Math.min(parent.getWidth(), 1600));
            try (PdfRenderer.Page page = renderer.openPage(position)) {
                Bitmap bitmap = Bitmap.createBitmap(width, width * page.getHeight() / page.getWidth(),
                        Bitmap.Config.ARGB_8888);
                bitmap.eraseColor(Color.WHITE);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                view.setImageBitmap(bitmap);
            }
            return view;
        }
    }
}

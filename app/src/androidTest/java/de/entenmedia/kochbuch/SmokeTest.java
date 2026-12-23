package de.entenmedia.kochbuch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** Runs on an emulator: import, PDF, backup and the three screens. Leaves pictures to look at. */
@RunWith(AndroidJUnit4.class)
public class SmokeTest {
    private static final String SAMPLE =
            "### REZEPT ###\nTitel: Omas Apfelkuchen\nKategorie: Kuchen\nPortionen: 12\nZutaten:\n200 g Butter\n"
            + "180 g Zucker\n4 Eier\n300 g Mehl\n5 Äpfel\nZubereitung:\nButter und Zucker schaumig rühren.\n"
            + "Die Eier einzeln unterrühren.\nMehl unterheben und backen.\nVorbereitungszeit: 25 Minuten\n"
            + "Backzeit: 45 Minuten\nTemperatur: 180 °C\nKühlzeit: 1 Stunde\nNotizen: Am zweiten Tag noch saftiger.\n"
            + "### REZEPT ###\nTitel: Quark-Sahne-Torte\nKategorie: Torten\nPortionen: 12\nZutaten:\n[Boden]\n"
            + "4 Eier\n120 g Zucker\n100 g Mehl\n[Füllung]\n500 ml Sahne\n500 g Quark\n6 Blatt Gelatine\n"
            + "[Außen herum]\n200 ml Sahne\n50 g Mandeln\nZubereitung:\n[Boden]\nEier und Zucker schlagen.\n"
            + "Mehl unterheben und backen.\n[Füllung]\nSahne steif schlagen und mit dem Quark mischen.\n"
            + "Backzeit: 25 Minuten\nKühlzeit: 4 Stunden\n"
            + "### REZEPT ###\nTitel: Vanillekipferl\nKategorie: Plätzchen\nZutaten:\n280 g Mehl\n210 g Butter\n"
            + "Zubereitung:\nVerkneten, formen und backen.\nRuhezeit: 1 Stunde\n";

    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void importPdfBackupAndScreens() throws Exception {
        Store store = Store.get(context);
        Book book = store.book();
        for (Recipe r : RecipeParser.parse(SAMPLE)) {
            for (String c : r.categories) book.addCategory(c);
            book.recipes.add(r);
        }
        assertEquals(3, book.recipes.size());

        Bitmap picture = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888);
        new Canvas(picture).drawColor(Color.rgb(190, 130, 70));
        File source = new File(context.getCacheDir(), "bild.png");
        save(picture, source);
        book.recipes.get(0).photo = store.addPhoto(context.getContentResolver(), Uri.fromFile(source));
        store.save();

        File pdf = new File(context.getFilesDir(), "test.pdf");
        try (FileOutputStream out = new FileOutputStream(pdf)) {
            PdfExporter.book(store, book, out);
        }
        try (PdfRenderer renderer = new PdfRenderer(
                ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY))) {
            // Cover, contents and one page per recipe.
            assertEquals(5, renderer.getPageCount());
            for (int i = 0; i < renderer.getPageCount(); i++) {
                try (PdfRenderer.Page page = renderer.openPage(i)) {
                    Bitmap b = Bitmap.createBitmap(page.getWidth(), page.getHeight(), Bitmap.Config.ARGB_8888);
                    b.eraseColor(Color.WHITE);
                    page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    save(b, new File(context.getFilesDir(), "seite" + (i + 1) + ".png"));
                }
            }
        }

        ByteArrayOutputStream backup = new ByteArrayOutputStream();
        store.writeBackup(backup);
        book.recipes.clear();
        store.readBackup(new ByteArrayInputStream(backup.toByteArray()));
        List<Recipe> restored = store.book().recipes;
        assertEquals(3, restored.size());
        assertTrue(store.photoFile(restored.get(0).photo).isFile());

        screen(new Intent(context, MainActivity.class), "bild-liste.png");
        screen(new Intent(context, EditActivity.class)
                .putExtra(EditActivity.RECIPE, restored.get(0).id), "bild-bearbeiten.png");
        screen(new Intent(context, PreviewActivity.class), "bild-vorschau.png");
    }

    private void screen(Intent intent, String name) throws Exception {
        try (ActivityScenario<?> scenario = ActivityScenario.launch(intent)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            Thread.sleep(2000);
            Bitmap shot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            assertNotNull(shot);
            save(shot, new File(context.getFilesDir(), name));
        }
    }

    private static void save(Bitmap b, File f) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}

package de.entenmedia.kochbuch;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** All books, saved as JSON plus a photo folder in the app's private storage. */
public final class Store {
    private final Context context;
    private final File photos;
    private final AtomicFile file;
    public final List<Book> books = new ArrayList<>();
    public int current = 0;

    /** One shared instance, owned by the application object. */
    public static Store get(Context c) {
        return ((KochbuchApp) c.getApplicationContext()).store();
    }

    Store(Context c) {
        context = c;
        photos = new File(c.getFilesDir(), "photos");
        file = new AtomicFile(new File(c.getFilesDir(), "data.json"));
        if (file.getBaseFile().exists()) {
            try {
                fromJson(new String(file.readFully(), StandardCharsets.UTF_8));
            } catch (IOException | JSONException e) {
                // Never overwrite data that cannot be read.
                throw new IllegalStateException("Daten nicht lesbar", e);
            }
        }
        if (books.isEmpty()) books.add(new Book());
    }

    public Book book() {
        if (current < 0 || current >= books.size()) current = 0;
        return books.get(current);
    }

    public void save() {
        FileOutputStream out = null;
        try {
            byte[] bytes = toJson().getBytes(StandardCharsets.UTF_8);
            out = file.startWrite();
            out.write(bytes);
            file.finishWrite(out);
        } catch (IOException | JSONException e) {
            if (out != null) file.failWrite(out);
            android.widget.Toast.makeText(context, "Speichern fehlgeschlagen: " + e.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    public File photoFile(String name) {
        return new File(photos, name);
    }

    /** Copies a picked image, scaled down and upright. Returns the new file name. */
    public String addPhoto(ContentResolver resolver, Uri uri) throws IOException {
        Bitmap bitmap = ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(resolver, uri), (decoder, info, source) -> {
                    int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (max > 1600) decoder.setTargetSampleSize((max + 1599) / 1600);
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
        if (!photos.isDirectory() && !photos.mkdirs()) throw new IOException("Fotoordner fehlt");
        String name = UUID.randomUUID() + ".jpg";
        try (OutputStream out = new FileOutputStream(photoFile(name))) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out);
        }
        return name;
    }

    public Bitmap photo(Recipe r) {
        return r.photo.isEmpty() ? null : BitmapFactory.decodeFile(photoFile(r.photo).getPath());
    }

    public void writeBackup(OutputStream target) throws IOException, JSONException {
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            zip.putNextEntry(new ZipEntry("data.json"));
            zip.write(toJson().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            File[] files = photos.listFiles();
            if (files == null) return;
            for (File f : files) {
                zip.putNextEntry(new ZipEntry("photos/" + f.getName()));
                java.nio.file.Files.copy(f.toPath(), zip);
                zip.closeEntry();
            }
        }
    }

    /** Replaces all books. Nothing changes if the file is not a valid backup. */
    public void readBackup(InputStream source) throws IOException, JSONException {
        String json = null;
        if (!photos.isDirectory() && !photos.mkdirs()) throw new IOException("Fotoordner fehlt");
        try (ZipInputStream zip = new ZipInputStream(source)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.getName().equals("data.json")) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    copy(zip, bytes);
                    json = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                } else if (e.getName().matches("photos/[A-Za-z0-9-]+\\.jpg")) {
                    try (OutputStream out = new FileOutputStream(photoFile(e.getName().substring(7)))) {
                        copy(zip, out);
                    }
                }
            }
        }
        if (json == null) throw new IOException("Das ist keine Kochbuch-Sicherung");
        String before = toJson();
        try {
            fromJson(json);
            if (books.isEmpty()) throw new JSONException("Sicherung ist leer");
        } catch (JSONException ex) {
            fromJson(before);
            throw ex;
        }
        save();
    }

    public static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[16384];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
    }

    private String toJson() throws JSONException {
        JSONArray list = new JSONArray();
        for (Book b : books) {
            JSONArray recipes = new JSONArray();
            for (Recipe r : b.recipes) {
                recipes.put(new JSONObject()
                        .put("id", r.id).put("title", r.title).put("servings", r.servings)
                        .put("categories", new JSONArray(r.categories))
                        .put("ingredients", r.ingredients).put("steps", r.steps)
                        .put("prepTime", r.prepTime).put("bakeTime", r.bakeTime).put("cookTime", r.cookTime)
                        .put("temperature", r.temperature).put("restTime", r.restTime).put("coolTime", r.coolTime)
                        .put("note", r.note).put("photo", r.photo).put("showPhoto", r.showPhoto)
                        .put("needsCheck", r.needsCheck));
            }
            list.put(new JSONObject().put("id", b.id).put("name", b.name).put("layout", b.layoutId)
                    .put("accent", b.accent).put("categories", new JSONArray(b.categories))
                    .put("recipes", recipes));
        }
        return new JSONObject().put("version", 1).put("current", current).put("books", list).toString();
    }

    private void fromJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        List<Book> loaded = new ArrayList<>();
        JSONArray list = root.getJSONArray("books");
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Book b = new Book();
            b.id = o.getString("id");
            b.name = o.getString("name");
            b.layoutId = o.optString("layout", b.layoutId);
            b.accent = o.optInt("accent", b.accent);
            b.categories = strings(o.optJSONArray("categories"));
            JSONArray recipes = o.getJSONArray("recipes");
            for (int k = 0; k < recipes.length(); k++) {
                JSONObject j = recipes.getJSONObject(k);
                Recipe r = new Recipe();
                r.id = j.getString("id");
                r.title = j.optString("title");
                r.servings = j.optString("servings");
                r.categories = strings(j.optJSONArray("categories"));
                r.ingredients = j.optString("ingredients");
                r.steps = j.optString("steps");
                r.prepTime = j.optString("prepTime");
                r.bakeTime = j.optString("bakeTime");
                r.cookTime = j.optString("cookTime");
                r.temperature = j.optString("temperature");
                r.restTime = j.optString("restTime");
                r.coolTime = j.optString("coolTime");
                r.note = j.optString("note");
                r.photo = j.optString("photo");
                r.showPhoto = j.optBoolean("showPhoto", true);
                r.needsCheck = j.optBoolean("needsCheck");
                b.recipes.add(r);
            }
            loaded.add(b);
        }
        books.clear();
        books.addAll(loaded);
        current = root.optInt("current");
    }

    private static List<String> strings(JSONArray a) throws JSONException {
        List<String> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        return out;
    }
}

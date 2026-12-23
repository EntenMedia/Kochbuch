package de.entenmedia.kochbuch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int PICK_TEXT = 1;
    private static final int SAVE_BACKUP = 2;
    private static final int LOAD_BACKUP = 3;
    private static final String GEMINI = "com.google.android.apps.bard";

    private static final class Row {
        final String category;
        final Recipe recipe;

        Row(String category, Recipe recipe) {
            this.category = category;
            this.recipe = recipe;
        }
    }

    private Store store;
    private TextView title;
    private EditText search;
    private LinearLayout selectionBar;
    private TextView hint;
    private final List<Row> rows = new ArrayList<>();
    private final Set<Recipe> selected = new LinkedHashSet<>();
    private String selectedCategory = "";
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = Store.get(this);
        int pad = Ui.dp(this, 12);

        LinearLayout root = Ui.column(this);
        root.setPadding(pad, pad, pad, 0);

        title = Ui.text(this, "", 24);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        LinearLayout head = Ui.row(this);
        head.addView(title, Ui.weight());
        head.addView(Ui.button(this, "Buch wechseln", this::chooseBook));
        root.addView(head);

        LinearLayout first = Ui.row(this);
        first.addView(Ui.button(this, "Import", this::importMenu), Ui.weight());
        first.addView(Ui.button(this, "Neues Rezept", () -> open(null)), Ui.weight());
        root.addView(first);
        LinearLayout second = Ui.row(this);
        second.addView(Ui.button(this, "Gemini öffnen", this::openGemini), Ui.weight());
        second.addView(Ui.button(this, "Buch als PDF", this::bookPdf), Ui.weight());
        second.addView(Ui.button(this, "Mehr", this::moreMenu), Ui.weight());
        root.addView(second);

        search = Ui.field(this, "Suchen", "", false);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        root.addView(search);

        hint = Ui.text(this, "Noch keine Rezepte. Tippe auf Import oder Neues Rezept.", 16);
        hint.setPadding(0, pad, 0, 0);
        root.addView(hint);

        adapter = new Adapter();
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Row r = rows.get(position);
            if (r.recipe == null) return;
            if (selected.isEmpty()) open(r.recipe);
            else toggle(r);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            Row r = rows.get(position);
            if (r.recipe != null) toggle(r);
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        selectionBar = Ui.column(this);
        LinearLayout a = Ui.row(this);
        a.addView(Ui.button(this, "Kategorie", this::assignCategories), Ui.weight());
        a.addView(Ui.button(this, "Anderes Buch", this::transfer), Ui.weight());
        a.addView(Ui.button(this, "Löschen", this::deleteSelected), Ui.weight());
        selectionBar.addView(a);
        LinearLayout b = Ui.row(this);
        b.addView(Ui.button(this, "Nach oben", () -> moveSelected(-1)), Ui.weight());
        b.addView(Ui.button(this, "Nach unten", () -> moveSelected(1)), Ui.weight());
        b.addView(Ui.button(this, "Fertig", () -> {
            selected.clear();
            refresh();
        }), Ui.weight());
        selectionBar.addView(b);
        root.addView(selectionBar);

        Ui.setContent(this, root);
        if (state == null) handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handle(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        Book book = store.book();
        title.setText(book.name);
        selected.retainAll(book.recipes);
        String q = search.getText().toString().trim().toLowerCase(Locale.GERMAN);
        rows.clear();
        for (Map.Entry<String, List<Recipe>> group : book.grouped().entrySet()) {
            List<Row> hits = new ArrayList<>();
            for (Recipe r : group.getValue()) {
                if (q.isEmpty() || (r.title + " " + r.ingredients).toLowerCase(Locale.GERMAN).contains(q)) {
                    hits.add(new Row(group.getKey(), r));
                }
            }
            if (!hits.isEmpty()) {
                rows.add(new Row(group.getKey(), null));
                rows.addAll(hits);
            }
        }
        hint.setVisibility(book.recipes.isEmpty() ? View.VISIBLE : View.GONE);
        selectionBar.setVisibility(selected.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private void saveAndRefresh() {
        store.save();
        refresh();
    }

    private void toggle(Row r) {
        if (!selected.remove(r.recipe)) {
            selected.add(r.recipe);
            selectedCategory = r.category;
        }
        refresh();
    }

    private void open(Recipe r) {
        Intent i = new Intent(this, EditActivity.class);
        if (r != null) i.putExtra(EditActivity.RECIPE, r.id);
        startActivity(i);
    }

    // Selection

    private void assignCategories() {
        Book book = store.book();
        List<String> names = new ArrayList<>(book.categories);
        names.add("+ Neue Kategorie");
        Ui.choose(this, "Verschieben nach", names.toArray(new String[0]), i -> {
            if (i < book.categories.size()) setCategory(book.categories.get(i));
            else Ui.ask(this, "Neue Kategorie", "", name -> setCategory(book.addCategory(name)));
        });
    }

    private void setCategory(String category) {
        for (Recipe r : selected) {
            r.categories.clear();
            r.categories.add(category);
        }
        selected.clear();
        saveAndRefresh();
    }

    private void transfer() {
        List<Book> others = new ArrayList<>(store.books);
        others.remove(store.book());
        if (others.isEmpty()) {
            toast("Lege zuerst ein zweites Buch an (Buch wechseln).");
            return;
        }
        Ui.choose(this, "In welches Buch?", names(others), i ->
                Ui.choose(this, "Wie?", new String[] {"Verschieben", "Kopieren"}, mode -> {
                    Book target = others.get(i);
                    for (Recipe r : selected) {
                        Recipe copy = copyOf(r, mode == 0);
                        List<String> cats = new ArrayList<>();
                        for (String c : copy.categories) cats.add(target.addCategory(c));
                        copy.categories = cats;
                        target.recipes.add(copy);
                        if (mode == 0) store.book().recipes.remove(r);
                    }
                    selected.clear();
                    saveAndRefresh();
                }));
    }

    private static Recipe copyOf(Recipe r, boolean keepId) {
        Recipe c = new Recipe();
        if (keepId) c.id = r.id;
        c.title = r.title;
        c.servings = r.servings;
        c.categories = new ArrayList<>(r.categories);
        c.ingredients = r.ingredients;
        c.steps = r.steps;
        c.prepTime = r.prepTime;
        c.bakeTime = r.bakeTime;
        c.cookTime = r.cookTime;
        c.temperature = r.temperature;
        c.restTime = r.restTime;
        c.coolTime = r.coolTime;
        c.note = r.note;
        c.photo = r.photo;
        c.showPhoto = r.showPhoto;
        c.needsCheck = r.needsCheck;
        return c;
    }

    private void deleteSelected() {
        Ui.confirm(this, selected.size() + " Rezept(e) wirklich löschen?", () -> {
            store.book().recipes.removeAll(selected);
            selected.clear();
            saveAndRefresh();
        });
    }

    private void moveSelected(int direction) {
        if (selected.size() != 1) {
            toast("Zum Sortieren genau ein Rezept markieren.");
            return;
        }
        store.book().move(selected.iterator().next(), selectedCategory, direction);
        saveAndRefresh();
    }

    // Books and categories

    private static String[] names(List<Book> books) {
        String[] out = new String[books.size()];
        for (int i = 0; i < out.length; i++) out[i] = books.get(i).name;
        return out;
    }

    private void chooseBook() {
        List<String> items = new ArrayList<>();
        for (Book b : store.books) items.add(b.name);
        items.add("+ Neues Buch");
        Ui.choose(this, "Buch", items.toArray(new String[0]), i -> {
            selected.clear();
            if (i < store.books.size()) {
                store.current = i;
                saveAndRefresh();
            } else {
                Ui.ask(this, "Name des Buchs", "", name -> {
                    Book b = new Book();
                    b.name = name;
                    store.books.add(b);
                    store.current = store.books.size() - 1;
                    saveAndRefresh();
                });
            }
        });
    }

    private void moreMenu() {
        String[] items = {"Kategorien verwalten", "Layout wählen", "Farbe wählen", "Buch umbenennen",
                "Buch löschen", "Sicherung speichern", "Sicherung laden", "Gemini-Auftrag kopieren"};
        Ui.choose(this, "Mehr", items, i -> {
            switch (i) {
                case 0: categories(); break;
                case 1: chooseLayout(); break;
                case 2: chooseColor(); break;
                case 3:
                    Ui.ask(this, "Name des Buchs", store.book().name, name -> {
                        store.book().name = name;
                        saveAndRefresh();
                    });
                    break;
                case 4: deleteBook(); break;
                case 5:
                    create(SAVE_BACKUP, "application/zip", "Kochbuch Sicherung.zip");
                    break;
                case 6:
                    Ui.confirm(this, "Die Sicherung ersetzt alle jetzigen Bücher. Weiter?", () -> {
                        Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        in.addCategory(Intent.CATEGORY_OPENABLE);
                        in.setType("application/zip");
                        startActivityForResult(in, LOAD_BACKUP);
                    });
                    break;
                default: copyPrompt(); break;
            }
        });
    }

    private void categories() {
        Book book = store.book();
        List<String> items = new ArrayList<>(book.categories);
        items.add("+ Neue Kategorie");
        Ui.choose(this, "Kategorien", items.toArray(new String[0]), i -> {
            if (i == book.categories.size()) {
                Ui.ask(this, "Neue Kategorie", "", name -> {
                    book.addCategory(name);
                    saveAndRefresh();
                    categories();
                });
                return;
            }
            String name = book.categories.get(i);
            Ui.choose(this, name, new String[] {"Umbenennen", "Nach oben", "Nach unten", "Löschen"}, action -> {
                if (action == 0) {
                    Ui.ask(this, "Umbenennen", name, neu -> {
                        book.renameCategory(name, neu);
                        saveAndRefresh();
                        categories();
                    });
                } else if (action == 3) {
                    Ui.confirm(this, "Kategorie löschen? Die Rezepte bleiben erhalten.", () -> {
                        book.deleteCategory(name);
                        saveAndRefresh();
                        categories();
                    });
                } else {
                    int j = i + (action == 1 ? -1 : 1);
                    if (j >= 0 && j < book.categories.size()) java.util.Collections.swap(book.categories, i, j);
                    saveAndRefresh();
                    categories();
                }
            });
        });
    }

    private void chooseLayout() {
        String[] items = new String[Layouts.ALL.size()];
        for (int i = 0; i < items.length; i++) items[i] = Layouts.ALL.get(i).name();
        Ui.choose(this, "Layout für das ganze Buch", items, i -> {
            store.book().layoutId = Layouts.ALL.get(i).id();
            saveAndRefresh();
        });
    }

    private void chooseColor() {
        int[] colors = {0xFF8A2846, 0xFF2F5D46, 0xFF27508A};
        Ui.choose(this, "Farbe", new String[] {"Weinrot", "Grün", "Blau"}, i -> {
            store.book().accent = colors[i];
            saveAndRefresh();
        });
    }

    private void deleteBook() {
        Ui.confirm(this, "Das Buch \"" + store.book().name + "\" mit allen Rezepten löschen?", () -> {
            store.books.remove(store.book());
            if (store.books.isEmpty()) store.books.add(new Book());
            store.current = 0;
            saveAndRefresh();
        });
    }

    // Gemini and import

    private void openGemini() {
        Intent i = getPackageManager().getLaunchIntentForPackage(GEMINI);
        if (i == null) toast("Die Gemini-App wurde nicht gefunden.");
        else startActivity(i);
    }

    private void copyPrompt() {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        clipboard.setPrimaryClip(ClipData.newPlainText("Gemini-Auftrag", RecipeParser.GEMINI_PROMPT));
        toast("Auftrag kopiert. In Gemini einfügen.");
    }

    private void bookPdf() {
        if (store.book().recipes.isEmpty()) {
            toast("Das Buch ist noch leer.");
            return;
        }
        startActivity(new Intent(this, PreviewActivity.class));
    }

    private void importMenu() {
        Ui.choose(this, "Import", new String[] {"Textdateien wählen", "Aus Zwischenablage einfügen"}, i -> {
            if (i == 0) {
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.setType("*/*");
                in.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"text/*", "application/octet-stream"});
                in.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(in, PICK_TEXT);
            } else {
                ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
                CharSequence text = clip == null ? null : clip.getItemAt(0).coerceToText(this);
                review(text == null ? new ArrayList<>() : RecipeParser.parse(text.toString()), 0);
            }
        });
    }

    /** Files or text shared to the app. */
    private void handle(Intent intent) {
        String action = intent.getAction();
        List<Uri> uris = new ArrayList<>();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri uri = stream(intent);
            if (uri != null) {
                uris.add(uri);
            } else {
                CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (text != null) review(RecipeParser.parse(text.toString()), 0);
                return;
            }
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            List<Uri> list = streams(intent);
            if (list != null) uris.addAll(list);
        }
        if (!uris.isEmpty()) importFiles(uris);
    }

    @SuppressWarnings("deprecation") // The typed variant only exists from Android 13.
    private static Uri stream(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) return intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        return intent.getParcelableExtra(Intent.EXTRA_STREAM);
    }

    @SuppressWarnings("deprecation")
    private static List<Uri> streams(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) return intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
        return intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
    }

    private void importFiles(List<Uri> uris) {
        List<Recipe> found = new ArrayList<>();
        int failed = 0;
        for (Uri uri : uris) {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("leer");
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    bytes.write(buffer, 0, n);
                    if (bytes.size() > 2_000_000) throw new IOException("zu groß");
                }
                List<Recipe> recipes = RecipeParser.parse(RecipeParser.decode(bytes.toByteArray()));
                if (recipes.isEmpty()) failed++;
                found.addAll(recipes);
            } catch (IOException | SecurityException e) {
                failed++;
            }
        }
        review(found, failed);
    }

    private void review(List<Recipe> found, int failed) {
        if (found.isEmpty()) {
            toast("Kein Rezept gefunden.");
            return;
        }
        StringBuilder message = new StringBuilder();
        for (Recipe r : found) {
            message.append("• ").append(r.displayTitle());
            String problems = RecipeParser.problems(r);
            if (!problems.isEmpty()) message.append("  ⚠ ").append(problems);
            message.append('\n');
        }
        if (failed > 0) message.append('\n').append(failed).append(" Datei(en) konnten nicht gelesen werden.");
        Book book = store.book();
        new AlertDialog.Builder(this)
                .setTitle(found.size() + " Rezept(e) in \"" + book.name + "\"")
                .setMessage(message)
                .setPositiveButton("Importieren", (d, w) -> {
                    for (Recipe r : found) {
                        Set<String> cats = new LinkedHashSet<>();
                        for (String c : r.categories) cats.add(book.addCategory(c));
                        r.categories = new ArrayList<>(cats);
                        book.recipes.add(r);
                    }
                    saveAndRefresh();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    // Files

    private void create(int request, String type, String name) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(type);
        i.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(i, request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        if (request == PICK_TEXT) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            importFiles(uris);
            return;
        }
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            if (request == SAVE_BACKUP) {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException("Datei nicht beschreibbar");
                    store.writeBackup(out);
                }
                toast("Sicherung gespeichert.");
            } else if (request == LOAD_BACKUP) {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Datei nicht lesbar");
                    store.readBackup(in);
                }
                selected.clear();
                refresh();
                toast("Sicherung geladen.");
            }
        } catch (IOException | JSONException | SecurityException e) {
            toast("Fehler: " + e.getMessage());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) { return rows.get(position).recipe == null ? 0 : 1; }

        @Override
        public View getView(int position, View reuse, ViewGroup parent) {
            Row row = rows.get(position);
            MainActivity c = MainActivity.this;
            int pad = Ui.dp(c, 12);
            if (row.recipe == null) {
                TextView t = reuse instanceof TextView ? (TextView) reuse : Ui.text(c, "", 16);
                t.setText(row.category);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextColor(getColor(R.color.wine));
                t.setPadding(0, pad, 0, pad / 2);
                return t;
            }
            CheckBox box = reuse instanceof CheckBox ? (CheckBox) reuse : new CheckBox(c);
            box.setClickable(false);
            box.setFocusable(false);
            box.setTextSize(18);
            box.setPadding(pad / 2, pad, 0, pad);
            box.setButtonDrawable(selected.isEmpty() ? null : getDrawable(android.R.drawable.checkbox_off_background));
            boolean on = selected.contains(row.recipe);
            if (!selected.isEmpty()) {
                box.setButtonDrawable(getDrawable(on ? android.R.drawable.checkbox_on_background
                        : android.R.drawable.checkbox_off_background));
            }
            box.setChecked(on);
            String mark = row.recipe.needsCheck ? "⚠ " : "";
            String label = mark + row.recipe.displayTitle();
            box.setText(label);
            return box;
        }
    }
}

package de.entenmedia.kochbuch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Editing saves automatically when the screen is left. */
public class EditActivity extends Activity {
    public static final String RECIPE = "recipe";
    private static final int PICK_PHOTO = 1;

    private Store store;
    private Book book;
    private Recipe recipe;
    private boolean deleted = false;
    private EditText title;
    private EditText servings;
    private EditText ingredients;
    private EditText steps;
    private EditText prep;
    private EditText rest;
    private EditText bake;
    private EditText cook;
    private EditText temperature;
    private EditText cool;
    private EditText note;
    private Button categories;
    private ImageView photo;
    private Switch showPhoto;
    private Button removePhoto;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = Store.get(this);
        book = store.book();
        String id = state != null ? state.getString(RECIPE) : getIntent().getStringExtra(RECIPE);
        recipe = id == null ? null : book.find(id);
        if (recipe == null) {
            recipe = new Recipe();
            if (id != null) recipe.id = id;
        }

        int pad = Ui.dp(this, 16);
        LinearLayout form = Ui.column(this);
        form.setPadding(pad, pad, pad, pad);

        title = add(form, "Titel", recipe.title, false);
        categories = Ui.button(this, "", this::chooseCategories);
        form.addView(categories);
        servings = add(form, "Portionen oder Stücke", recipe.servings, false);
        ingredients = add(form, "Zutaten: eine pro Zeile, Gruppen als [Boden]", recipe.ingredients, true);
        steps = add(form, "Zubereitung: ein Schritt pro Zeile, Gruppen als [Boden]", recipe.steps, true);
        prep = add(form, "Vorbereitungszeit", recipe.prepTime, false);
        rest = add(form, "Ruhezeit", recipe.restTime, false);
        bake = add(form, "Backzeit", recipe.bakeTime, false);
        cook = add(form, "Kochzeit", recipe.cookTime, false);
        temperature = add(form, "Temperatur", recipe.temperature, false);
        cool = add(form, "Kühlzeit", recipe.coolTime, false);
        note = add(form, "Notizen", recipe.note, true);

        photo = new ImageView(this);
        photo.setAdjustViewBounds(true);
        photo.setMaxHeight(Ui.dp(this, 200));
        form.addView(photo);
        form.addView(Ui.button(this, "Foto wählen", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, PICK_PHOTO);
        }));
        removePhoto = Ui.button(this, "Foto entfernen", () -> {
            recipe.photo = "";
            showPhotoState();
        });
        form.addView(removePhoto);
        showPhoto = new Switch(this);
        showPhoto.setText(R.string.show_photo);
        showPhoto.setChecked(recipe.showPhoto);
        form.addView(showPhoto);

        form.addView(Ui.button(this, "Speichern", () -> {
            recipe.needsCheck = false;
            finish();
        }));
        form.addView(Ui.button(this, "Vorschau als PDF", () -> {
            if (!keep()) {
                Toast.makeText(this, "Das Rezept ist noch leer.", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, PreviewActivity.class).putExtra(RECIPE, recipe.id));
        }));
        form.addView(Ui.button(this, "Rezept löschen", () -> Ui.confirm(this, "Rezept wirklich löschen?", () -> {
            book.recipes.remove(recipe);
            store.save();
            deleted = true;
            finish();
        })));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        Ui.setContent(this, scroll);
        showCategories();
        showPhotoState();
    }

    private EditText add(LinearLayout form, String label, String value, boolean multiline) {
        form.addView(Ui.text(this, label, 13));
        EditText e = Ui.field(this, "", value, multiline);
        form.addView(e);
        return e;
    }

    private void showCategories() {
        categories.setText(recipe.categories.isEmpty()
                ? "Kategorie wählen" : "Kategorie: " + String.join(", ", recipe.categories));
    }

    private void showPhotoState() {
        boolean has = !recipe.photo.isEmpty();
        photo.setImageBitmap(store.photo(recipe));
        photo.setVisibility(has ? View.VISIBLE : View.GONE);
        removePhoto.setVisibility(has ? View.VISIBLE : View.GONE);
        showPhoto.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void chooseCategories() {
        List<String> names = new ArrayList<>(book.categories);
        boolean[] checked = new boolean[names.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = recipe.categories.contains(names.get(i));
        new AlertDialog.Builder(this)
                .setTitle("Kategorien")
                .setMultiChoiceItems(names.toArray(new String[0]), checked, (d, i, on) -> checked[i] = on)
                .setPositiveButton("OK", (d, w) -> {
                    recipe.categories.clear();
                    for (int i = 0; i < checked.length; i++) if (checked[i]) recipe.categories.add(names.get(i));
                    showCategories();
                })
                .setNeutralButton("+ Neue", (d, w) -> Ui.ask(this, "Neue Kategorie", "", name -> {
                    String c = book.addCategory(name);
                    if (!recipe.categories.contains(c)) recipe.categories.add(c);
                    showCategories();
                }))
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private static String value(EditText e) {
        return e.getText().toString().trim();
    }

    /** Takes over the fields. Returns false for a new recipe that is still empty. */
    private boolean keep() {
        recipe.title = value(title);
        recipe.servings = value(servings);
        recipe.ingredients = value(ingredients);
        recipe.steps = value(steps);
        recipe.prepTime = value(prep);
        recipe.restTime = value(rest);
        recipe.bakeTime = value(bake);
        recipe.cookTime = value(cook);
        recipe.temperature = value(temperature);
        recipe.coolTime = value(cool);
        recipe.note = value(note);
        recipe.showPhoto = showPhoto.isChecked();
        if (book.find(recipe.id) == null) {
            if (recipe.isEmpty()) return false;
            book.recipes.add(recipe);
        }
        store.save();
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!deleted) keep();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(RECIPE, recipe.id);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_PHOTO || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        // Decoding a large photo takes a moment, so it must not block the screen.
        new Thread(() -> {
            try {
                String name = store.addPhoto(getContentResolver(), uri);
                runOnUiThread(() -> usePhoto(name));
            } catch (IOException | SecurityException e) {
                runOnUiThread(() -> Toast.makeText(getApplicationContext(),
                        "Foto konnte nicht geladen werden.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void usePhoto(String name) {
        recipe.photo = name;
        recipe.showPhoto = true;
        if (isDestroyed()) {
            store.save();
            return;
        }
        showPhoto.setChecked(true);
        keep();
        showPhotoState();
    }
}

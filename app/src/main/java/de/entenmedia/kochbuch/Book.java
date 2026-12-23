package de.entenmedia.kochbuch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A book with its own categories, layout and recipes. The list order is the manual order. */
public class Book {
    public static final String NO_CATEGORY = "Ohne Kategorie";

    public String id = UUID.randomUUID().toString();
    public String name = "Mein Kochbuch";
    public String layoutId = "klassisch";
    public int accent = 0xFF8A2846;
    public List<String> categories = new ArrayList<>();
    public List<Recipe> recipes = new ArrayList<>();

    public Recipe find(String recipeId) {
        for (Recipe r : recipes) if (r.id.equals(recipeId)) return r;
        return null;
    }

    /** Returns the existing spelling of a category, adding it if it is new. */
    public String addCategory(String name) {
        String n = name.trim();
        for (String c : categories) if (c.equalsIgnoreCase(n)) return c;
        categories.add(n);
        return n;
    }

    public void renameCategory(String old, String neu) {
        int i = categories.indexOf(old);
        String n = neu.trim();
        if (i < 0 || n.isEmpty()) return;
        boolean merge = false;
        for (int j = 0; j < categories.size(); j++) {
            if (j != i && categories.get(j).equalsIgnoreCase(n)) {
                n = categories.get(j);
                merge = true;
            }
        }
        for (Recipe r : recipes) {
            int k = r.categories.indexOf(old);
            if (k < 0) continue;
            if (r.categories.contains(n) && !n.equals(old)) r.categories.remove(k);
            else r.categories.set(k, n);
        }
        if (merge) categories.remove(i);
        else categories.set(i, n);
    }

    /** Recipes stay in the book, they only lose this category. */
    public void deleteCategory(String name) {
        categories.remove(name);
        for (Recipe r : recipes) r.categories.remove(name);
    }

    /** Category name to recipes, in book order. Empty categories are left out. */
    public Map<String, List<Recipe>> grouped() {
        Map<String, List<Recipe>> out = new LinkedHashMap<>();
        for (String c : categories) {
            List<Recipe> list = new ArrayList<>();
            for (Recipe r : recipes) if (r.categories.contains(c)) list.add(r);
            if (!list.isEmpty()) out.put(c, list);
        }
        List<Recipe> rest = new ArrayList<>();
        for (Recipe r : recipes) if (r.categories.isEmpty()) rest.add(r);
        if (!rest.isEmpty()) out.put(NO_CATEGORY, rest);
        return out;
    }

    /** Every recipe exactly once, in the order it is printed. */
    public List<Recipe> printOrder() {
        List<Recipe> out = new ArrayList<>();
        for (List<Recipe> list : grouped().values()) {
            for (Recipe r : list) if (!out.contains(r)) out.add(r);
        }
        return out;
    }

    /** Swaps a recipe with its neighbour inside one category. */
    public void move(Recipe r, String category, int direction) {
        List<Recipe> list = grouped().get(category);
        if (list == null) return;
        int i = list.indexOf(r);
        int j = i + direction;
        if (i < 0 || j < 0 || j >= list.size()) return;
        int a = recipes.indexOf(r);
        int b = recipes.indexOf(list.get(j));
        recipes.set(a, list.get(j));
        recipes.set(b, r);
    }
}

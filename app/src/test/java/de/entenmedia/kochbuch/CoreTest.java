package de.entenmedia.kochbuch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class CoreTest {
    private static final String TWO = "Hier ist die Datei:\n### REZEPT ###\n**Titel:** Torte\nKategorie: Torten, Süßes\n"
            + "Zutaten:\n[Boden]\n- 4 Eier\n1.5 kg Mehl\n[Füllung]\n500 ml Sahne [?]\nZubereitung:\nBoden:\n1. Rühren.\n"
            + "Kühlzeit: 4 Stunden\n### REZEPT ###\nTitel: Kipferl\nZutaten:\nMehl\nZubereitung:\nBacken.\n";

    @Test
    public void parsesSeveralRecipesWithGroups() {
        List<Recipe> list = RecipeParser.parse(TWO);
        assertEquals(2, list.size());
        Recipe t = list.get(0);
        assertEquals("Torte", t.title);
        assertEquals(2, t.categories.size());
        assertEquals("4 Stunden", t.coolTime);
        assertTrue(t.needsCheck);
        List<TextBlocks.Group> g = TextBlocks.parse(t.ingredients, false);
        assertEquals(2, g.size());
        assertEquals("4 Eier", g.get(0).lines.get(0));
        assertEquals("1.5 kg Mehl", g.get(0).lines.get(1));
        assertEquals("Rühren.", TextBlocks.parse(t.steps, true).get(0).lines.get(0));
    }

    @Test
    public void categoriesCanBeRenamedMergedAndDeleted() {
        Book b = new Book();
        b.recipes.addAll(RecipeParser.parse(TWO));
        for (Recipe r : b.recipes) for (int i = 0; i < r.categories.size(); i++) b.addCategory(r.categories.get(i));
        b.renameCategory("Süßes", "Torten");
        assertEquals(1, b.categories.size());
        assertEquals(1, b.recipes.get(0).categories.size());
        b.deleteCategory("Torten");
        assertEquals(2, b.grouped().get(Book.NO_CATEGORY).size());
        assertEquals(2, b.printOrder().size());
    }
}

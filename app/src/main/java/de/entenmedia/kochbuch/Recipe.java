package de.entenmedia.kochbuch;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One recipe. Holds content only; the look is decided by a {@link BookLayout}. */
public class Recipe {
    public String id = UUID.randomUUID().toString();
    public String title = "";
    public String servings = "";
    public List<String> categories = new ArrayList<>();
    /** One item per line, group headings as "[Name]". */
    public String ingredients = "";
    public String steps = "";
    public String prepTime = "";
    public String bakeTime = "";
    public String cookTime = "";
    public String temperature = "";
    public String restTime = "";
    public String coolTime = "";
    public String note = "";
    /** File name inside the photo folder, empty if there is no photo. */
    public String photo = "";
    public boolean showPhoto = true;
    public boolean needsCheck = false;

    public boolean isEmpty() {
        return (title + servings + ingredients + steps + prepTime + bakeTime + cookTime
                + temperature + restTime + coolTime + note + photo).trim().isEmpty();
    }

    public String displayTitle() {
        return title.trim().isEmpty() ? "Ohne Titel" : title.trim();
    }
}

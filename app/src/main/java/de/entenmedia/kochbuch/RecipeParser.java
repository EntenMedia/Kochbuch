package de.entenmedia.kochbuch;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the text files that Gemini produces. */
public final class RecipeParser {
    /** The instruction to paste into Gemini. It matches what {@link #parse} reads. */
    public static final String GEMINI_PROMPT =
            "Alle Fotos dieser Nachricht gehören zu genau einem Rezept, außer ich schreibe etwas anderes. "
            + "Schreibe das Rezept ab. Erfinde nichts und markiere Unleserliches mit [?]. "
            + "Gib eine TXT-Datei zum Herunterladen aus, ohne Markdown, genau in diesem Format. "
            + "Unbekannte Felder bleiben leer.\n\n"
            + "### REZEPT ###\n"
            + "Titel:\nKategorie:\nPortionen:\n"
            + "Zutaten:\n(eine Zutat pro Zeile; bei Teilen wie Boden oder Füllung davor eine eigene Zeile [Boden])\n"
            + "Zubereitung:\n(ein Schritt pro Zeile, Teile ebenfalls mit [Name])\n"
            + "Vorbereitungszeit:\nBackzeit:\nKochzeit:\nTemperatur:\nRuhezeit:\nKühlzeit:\nNotizen:";

    private static final Pattern SEPARATOR =
            Pattern.compile("^#{2,}\\s*REZEPT\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FIELD = Pattern.compile(
            "^(Titel|Kategorie|Portionen|Zutaten|Zubereitung|Vorbereitungszeit|Vorbereitung|Backzeit|Kochzeit"
            + "|Temperatur|Ruhezeit|Kühlzeit|Abkühlzeit|Notizen|Notiz)\\s*:\\s*(.*)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private RecipeParser() { }

    public static String decode(byte[] bytes) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            text = new String(bytes, Charset.forName("windows-1252"));
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    public static List<Recipe> parse(String text) {
        List<Recipe> out = new ArrayList<>();
        Recipe r = new Recipe();
        String field = "";
        for (String raw : text.replace("\r", "").split("\n")) {
            String line = raw.trim().replace("**", "").replace("__", "");
            if (line.startsWith("```")) continue;
            if (SEPARATOR.matcher(line).matches()) {
                add(out, r);
                r = new Recipe();
                field = "";
                continue;
            }
            line = line.replaceFirst("^#{1,6}\\s+", "");
            Matcher m = FIELD.matcher(line);
            if (m.matches()) {
                String name = m.group(1).toLowerCase(Locale.GERMAN);
                // A second title without a separator starts the next recipe.
                if (name.equals("titel") && !r.title.isEmpty()) {
                    add(out, r);
                    r = new Recipe();
                }
                field = name;
                line = m.group(2).trim();
            }
            if (!line.isEmpty()) put(r, field, line);
        }
        add(out, r);
        return out;
    }

    private static void put(Recipe r, String field, String v) {
        switch (field) {
            case "titel": r.title = join(r.title, v, " "); break;
            case "kategorie":
                for (String c : v.split("[,;/]")) if (!c.trim().isEmpty()) r.categories.add(c.trim());
                break;
            case "portionen": r.servings = join(r.servings, v, " "); break;
            case "zutaten": r.ingredients = join(r.ingredients, v, "\n"); break;
            case "zubereitung": r.steps = join(r.steps, v, "\n"); break;
            case "vorbereitungszeit":
            case "vorbereitung": r.prepTime = join(r.prepTime, v, " "); break;
            case "backzeit": r.bakeTime = join(r.bakeTime, v, " "); break;
            case "kochzeit": r.cookTime = join(r.cookTime, v, " "); break;
            case "temperatur": r.temperature = join(r.temperature, v, " "); break;
            case "ruhezeit": r.restTime = join(r.restTime, v, " "); break;
            case "kühlzeit":
            case "abkühlzeit": r.coolTime = join(r.coolTime, v, " "); break;
            case "notizen":
            case "notiz": r.note = join(r.note, v, "\n"); break;
            default: break; // Text before the first field, for example a greeting.
        }
    }

    private static String join(String a, String b, String separator) {
        return a.isEmpty() ? b : a + separator + b;
    }

    private static void add(List<Recipe> out, Recipe r) {
        if (r.isEmpty()) return;
        r.needsCheck = !problems(r).isEmpty();
        out.add(r);
    }

    public static String problems(Recipe r) {
        List<String> p = new ArrayList<>();
        if (r.title.isEmpty()) p.add("Titel fehlt");
        if (r.ingredients.isEmpty()) p.add("Zutaten fehlen");
        if (r.steps.isEmpty()) p.add("Zubereitung fehlt");
        if ((r.title + r.servings + r.ingredients + r.steps + r.bakeTime + r.temperature + r.note).contains("[?]")) {
            p.add("Unleserliches [?]");
        }
        return String.join(", ", p);
    }
}

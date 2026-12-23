package de.entenmedia.kochbuch;

import java.util.ArrayList;
import java.util.List;

/** Splits ingredient or step text into groups. */
public final class TextBlocks {
    public static final class Group {
        public final String name;
        public final List<String> lines = new ArrayList<>();

        Group(String name) {
            this.name = name;
        }
    }

    private TextBlocks() { }

    public static List<Group> parse(String text, boolean numberedSteps) {
        List<Group> out = new ArrayList<>();
        Group current = new Group("");
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            String heading = heading(line);
            if (heading != null) {
                if (!current.lines.isEmpty() || !current.name.isEmpty()) out.add(current);
                current = new Group(heading);
                continue;
            }
            line = line.replaceFirst("^[-*•]\\s+", "");
            if (numberedSteps) line = line.replaceFirst("^\\d{1,2}[.)]\\s+", "");
            if (!line.isEmpty()) current.lines.add(line);
        }
        if (!current.lines.isEmpty() || !current.name.isEmpty()) out.add(current);
        return out;
    }

    private static String heading(String line) {
        if (line.length() > 2 && line.startsWith("[") && line.endsWith("]") && !line.equals("[?]")) {
            return line.substring(1, line.length() - 1).trim();
        }
        if (line.length() <= 40 && line.endsWith(":") && !line.matches("^\\d.*")) {
            return line.substring(0, line.length() - 1).trim();
        }
        return null;
    }
}

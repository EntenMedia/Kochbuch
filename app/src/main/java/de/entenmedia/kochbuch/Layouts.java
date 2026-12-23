package de.entenmedia.kochbuch;

import java.util.Arrays;
import java.util.List;

public final class Layouts {
    public static final List<BookLayout> ALL = Arrays.<BookLayout>asList(new ClassicLayout());

    private Layouts() { }

    public static BookLayout byId(String id) {
        for (BookLayout l : ALL) if (l.id().equals(id)) return l;
        return ALL.get(0);
    }
}

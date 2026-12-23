package de.entenmedia.kochbuch;

import android.graphics.Bitmap;

/** The look of a recipe. New layouts implement this and are listed in {@link Layouts}. */
public interface BookLayout {
    /** Stored in the book, must never change. */
    String id();

    String name();

    /**
     * Writes one recipe, starting on a new page.
     *
     * @param withPhoto reserves the photo box
     * @param photo     may be null while pages are only counted
     */
    void render(PageWriter w, Book book, Recipe r, boolean withPhoto, Bitmap photo);
}

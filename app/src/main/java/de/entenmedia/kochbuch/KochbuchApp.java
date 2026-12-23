package de.entenmedia.kochbuch;

import android.app.Application;

public class KochbuchApp extends Application {
    private Store store;

    synchronized Store store() {
        if (store == null) store = new Store(this);
        return store;
    }
}

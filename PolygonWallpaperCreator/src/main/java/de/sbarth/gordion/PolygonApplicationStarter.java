package de.sbarth.gordion;

import javafx.application.Application;

public final class PolygonApplicationStarter {
    private PolygonApplicationStarter() {
    }

    static void main(final String[] args) {
        System.out.println("Property" + System.getProperty("myprop"));

        Application.launch(PolygonApplication.class, args);
    }
}


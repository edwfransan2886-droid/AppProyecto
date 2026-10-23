package com.example.appproyecto;

import com.google.firebase.database.DataSnapshot;

public final class ContadoresUtils {

    private ContadoresUtils() {}

    public static int contarIngredientes(DataSnapshot neveraSnapshot) {
        if (neveraSnapshot == null || !neveraSnapshot.exists()) {
            return 0;
        }
        int count = 0;
        for (DataSnapshot child : neveraSnapshot.getChildren()) {
            String nombre = child.child("nombre").getValue(String.class);
            if (nombre != null && !nombre.trim().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public static int contarRecetas(DataSnapshot neveraSnapshot, DataSnapshot recetasIaSnapshot) {
        if (neveraSnapshot == null || !neveraSnapshot.exists() || neveraSnapshot.getChildrenCount() == 0) {
            return 0;
        }
        boolean hasIngredients = false;
        for (DataSnapshot child : neveraSnapshot.getChildren()) {
            String nombre = child.child("nombre").getValue(String.class);
            if (nombre != null && !nombre.trim().isEmpty()) {
                hasIngredients = true;
                break;
            }
        }
        if (!hasIngredients) {
            return 0;
        }

        int countIa = 0;
        if (recetasIaSnapshot != null && recetasIaSnapshot.exists()) {
            for (DataSnapshot child : recetasIaSnapshot.getChildren()) {
                String key = child.getKey();
                if (key == null || key.equals("lista") || key.equals("pasos") || key.equals("imagenes_v3")) continue;
                if (child.hasChild("nombre") || key.startsWith("ia_")) {
                    countIa++;
                }
            }
            if (countIa == 0) {
                DataSnapshot recetasSnap = recetasIaSnapshot.child("recetas");
                if (recetasSnap.exists()) {
                    countIa = (int) recetasSnap.getChildrenCount();
                }
            }
        }
        return RecipeCatalog.getRecipes().size() + countIa;
    }

    public static int contarPlanes(DataSnapshot planesSnapshot) {
        if (planesSnapshot == null || !planesSnapshot.exists()) {
            return 0;
        }
        return (int) planesSnapshot.getChildrenCount();
    }
}

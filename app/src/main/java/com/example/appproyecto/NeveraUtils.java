package com.example.appproyecto;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class NeveraUtils {

    private NeveraUtils() {}

    public static final List<String> ORDEN_CATEGORIAS = Arrays.asList(
            "Frutas",
            "Verduras",
            "Lácteos",
            "Carnes",
            "Granos y cereales",
            "Bebidas",
            "Condimentos y salsas",
            "Otros",
            "Sin categoría"
    );

    public static String quitarTildes(String texto) {
        if (texto == null) return "";
        String normalized = Normalizer.normalize(texto, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{M}", "");
    }

    public static String normalizarClave(String nombre) {
        if (nombre == null) return "";
        String minuscula = nombre.toLowerCase(Locale.ROOT);
        String sinTildes = quitarTildes(minuscula);
        String soloAlfanumerico = sinTildes.replaceAll("[^a-z0-9 ]", " ");
        String limpio = soloAlfanumerico.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) return "";

        String[] palabras = limpio.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < palabras.length; i++) {
            if (i > 0) sb.append(" ");
            sb.append(normalizarPalabra(palabras[i]));
        }
        return sb.toString();
    }

    private static String normalizarPalabra(String palabra) {
        if (palabra == null || palabra.length() <= 3) return palabra != null ? palabra : "";
        String res = palabra;
        if (res.endsWith("ces")) {
            res = res.substring(0, res.length() - 3) + "z";
        } else if (res.endsWith("s") && !res.endsWith("ss")) {
            res = res.substring(0, res.length() - 1);
        }
        if (res.length() > 3 && res.endsWith("e")) {
            char prev = res.charAt(res.length() - 2);
            if (prev == 'l' || prev == 'n' || prev == 'r' || prev == 'd' || prev == 'j') {
                res = res.substring(0, res.length() - 1);
            }
        }
        return res;
    }

    public static String capitalizar(String texto) {
        if (texto == null || texto.trim().isEmpty()) return "";
        String trim = texto.trim();
        return trim.substring(0, 1).toUpperCase(Locale.ROOT) + trim.substring(1);
    }

    public static boolean tieneIngrediente(String nombreIngrediente, Set<String> clavesNevera) {
        if (nombreIngrediente == null || clavesNevera == null || clavesNevera.isEmpty()) {
            return false;
        }
        String reqNorm = normalizarClave(nombreIngrediente);
        if (reqNorm.isEmpty()) return false;

        for (String fridgeItem : clavesNevera) {
            if (fridgeItem == null) continue;
            String fridgeNorm = normalizarClave(fridgeItem);
            if (fridgeNorm.isEmpty()) continue;

            if (reqNorm.equals(fridgeNorm)) {
                return true;
            }

            if (contienePalabraCompleta(reqNorm, fridgeNorm) || contienePalabraCompleta(fridgeNorm, reqNorm)) {
                return true;
            }

            String primeraP1 = obtenerPrimeraPalabraLarga(reqNorm);
            String primeraP2 = obtenerPrimeraPalabraLarga(fridgeNorm);
            if (!primeraP1.isEmpty() && reqNorm.contains(primeraP1) && fridgeNorm.contains(primeraP1)) {
                return true;
            }
            if (!primeraP2.isEmpty() && reqNorm.contains(primeraP2) && fridgeNorm.contains(primeraP2)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contienePalabraCompleta(String texto, String sub) {
        if (texto == null || sub == null || sub.isEmpty()) return false;
        String paddedTexto = " " + texto + " ";
        String paddedSub = " " + sub + " ";
        return paddedTexto.contains(paddedSub);
    }

    private static String obtenerPrimeraPalabraLarga(String texto) {
        if (texto == null || texto.isEmpty()) return "";
        String[] palabras = texto.split(" ");
        for (String p : palabras) {
            if (p.length() > 3) {
                return p;
            }
        }
        return "";
    }

    public static String clasificarCategoria(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) return "Otros";
        String clave = " " + normalizarClave(nombre) + " ";

        if (clave.contains(" tomate de arbol ")) {
            return "Frutas";
        }

        String[] bebidas = {"jugo", "zumo", "gaseosa", "refresco", "agua", "cerveza", "vino", "cafe", "te", "bebida", "malta", "soda", "limonada", "kumis"};
        if (coincideLista(clave, bebidas)) return "Bebidas";

        String[] condimentos = {"sal", "azucar", "aceite", "vinagre", "salsa", "mayonesa", "ketchup", "mostaza", "pimienta", "oregano", "comino", "canela", "miel", "especia", "caldo", "mermelada", "pimenton ahumado", "panela", "laurel", "tomillo", "romero", "paprika"};
        if (coincideLista(clave, condimentos)) return "Condimentos y salsas";

        String[] lacteos = {"leche", "queso", "yogur", "yogurt", "mantequilla", "crema de leche", "huevo", "cuajada", "arequipe", "nata", "kefir", "requeson", "margarina"};
        if (coincideLista(clave, lacteos)) return "Lácteos";

        String[] carnes = {"pollo", "carne", "res", "ternera", "cerdo", "filete", "jamon", "salchicha", "chorizo", "tocino", "pavo", "pescado", "atun", "salmon", "tilapia", "camaron", "marisco", "costilla", "lomo", "pechuga", "muslo", "mortadela", "salami", "sardina", "trucha", "chuleta", "hamburguesa"};
        if (coincideLista(clave, carnes)) return "Carnes";

        String[] granos = {"arroz", "pasta", "espagueti", "fideo", "frijol", "lenteja", "garbanzo", "avena", "harina", "pan", "cereal", "quinoa", "galleta", "arepa", "granola"};
        if (coincideLista(clave, granos)) return "Granos y cereales";

        String[] frutas = {"manzana", "pera", "banano", "banana", "platano", "guineo", "naranja", "mandarina", "limon", "lima", "fresa", "uva", "ciruela", "coco", "mango", "pina", "papaya", "sandia", "patilla", "melon", "kiwi", "durazno", "cereza", "mora", "arandano", "frambuesa", "guayaba", "maracuya", "lulo", "granadilla", "guanabana", "curuba", "pitahaya", "feijoa", "uchuva", "higo", "granada", "mamoncillo", "zapote", "toronja", "fruta"};
        if (coincideLista(clave, frutas)) return "Frutas";

        String[] verduras = {"tomate", "lechuga", "cebolla", "zanahoria", "ajo", "pimiento", "pimenton", "brocoli", "coliflor", "repollo", "espinaca", "acelga", "pepino", "calabacin", "berenjena", "apio", "remolacha", "papa", "patata", "yuca", "arracacha", "champinon", "hongo", "maiz", "mazorca", "arveja", "habichuela", "cilantro", "perejil", "puerro", "rabano", "aguacate", "ahuyama", "calabaza", "esparrago", "jengibre", "albahaca", "aji", "batata", "verdura"};
        if (coincideLista(clave, verduras)) return "Verduras";

        return "Otros";
    }

    private static boolean coincideLista(String claveNombre, String[] listaPalabras) {
        for (String p : listaPalabras) {
            String pNorm = normalizarClave(p);
            if (!pNorm.isEmpty() && claveNombre.contains(" " + pNorm + " ")) {
                return true;
            }
        }
        return false;
    }

    public static String categoriaValidaOClasificar(String sugerida, String nombre) {
        if (sugerida != null && !sugerida.trim().isEmpty()) {
            String sugNorm = quitarTildes(sugerida.trim()).toLowerCase(Locale.ROOT);
            for (String catValida : ORDEN_CATEGORIAS) {
                if (catValida.equals("Otros") || catValida.equals("Sin categoría")) continue;
                String valNorm = quitarTildes(catValida).toLowerCase(Locale.ROOT);
                if (sugNorm.equals(valNorm)) {
                    return catValida;
                }
            }
        }
        return clasificarCategoria(nombre);
    }

    public static boolean esCategoriaGenerica(String categoria) {
        if (categoria == null || categoria.trim().isEmpty()) return true;
        String norm = quitarTildes(categoria.trim()).toLowerCase(Locale.ROOT);
        return norm.equals("sin categoria") || norm.equals("otros");
    }

    public static double aNumero(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(value.toString().trim());
            } catch (NumberFormatException ignored) {}
        }
        return 1.0;
    }

    public static Object numeroParaFirebase(double val) {
        if (val == Math.floor(val) && !Double.isInfinite(val)) {
            return (long) val;
        } else {
            return val;
        }
    }

    public static String normalizarUnidad(String unidad) {
        if (unidad == null) return "uds";
        String trim = unidad.trim().toLowerCase(Locale.ROOT);
        if (trim.isEmpty() || trim.equals("ud") || trim.equals("unidad") || trim.equals("unidades") || trim.equals("uds")) {
            return "uds";
        }
        return unidad.trim();
    }

    public static class NuevoIngrediente {
        public String nombre;
        public double cantidad;
        public String unidad;
        public String categoria;

        public NuevoIngrediente(String nombre, double cantidad, String unidad, String categoria) {
            this.nombre = nombre;
            this.cantidad = cantidad;
            this.unidad = unidad;
            this.categoria = categoria;
        }
    }

    public interface Callback {
        void onSuccess(int creados, int actualizados);
        void onError(Exception e);
    }

    public static void agregarIngredientes(DatabaseReference neveraRef, List<NuevoIngrediente> nuevos, Callback cb) {
        if (neveraRef == null) {
            if (cb != null) cb.onError(new IllegalArgumentException("neveraRef es nulo"));
            return;
        }
        if (nuevos == null || nuevos.isEmpty()) {
            if (cb != null) cb.onSuccess(0, 0);
            return;
        }

        neveraRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Map<String, String> existPushIds = new HashMap<>();
                Map<String, Double> existCantidades = new HashMap<>();
                Map<String, String> existCategorias = new HashMap<>();

                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String pushId = child.getKey();
                        String nom = child.child("nombre").getValue(String.class);
                        Object cantObj = child.child("cantidad").getValue();
                        String uni = child.child("unidad").getValue(String.class);
                        String cat = child.child("categoria").getValue(String.class);

                        if (nom == null || nom.trim().isEmpty()) continue;

                        String clave = normalizarClave(nom) + "|" + normalizarUnidad(uni);
                        if (!existPushIds.containsKey(clave)) {
                            existPushIds.put(clave, pushId);
                            existCantidades.put(clave, aNumero(cantObj));
                            existCategorias.put(clave, cat);
                        }
                    }
                }

                Map<String, Double> nuevosAgrupadosCant = new HashMap<>();
                Map<String, String> nuevosAgrupadosNombre = new HashMap<>();
                Map<String, String> nuevosAgrupadosUnidad = new HashMap<>();
                Map<String, String> nuevosAgrupadosCategoria = new HashMap<>();
                List<String> ordenClavesNuevas = new ArrayList<>();

                for (NuevoIngrediente item : nuevos) {
                    if (item == null || item.nombre == null || item.nombre.trim().isEmpty()) continue;
                    String normUni = normalizarUnidad(item.unidad);
                    String clave = normalizarClave(item.nombre) + "|" + normUni;

                    if (!nuevosAgrupadosCant.containsKey(clave)) {
                        ordenClavesNuevas.add(clave);
                        nuevosAgrupadosCant.put(clave, item.cantidad);
                        nuevosAgrupadosNombre.put(clave, item.nombre);
                        nuevosAgrupadosUnidad.put(clave, normUni);
                        nuevosAgrupadosCategoria.put(clave, categoriaValidaOClasificar(item.categoria, item.nombre));
                    } else {
                        Double cantPrev = nuevosAgrupadosCant.get(clave);
                        double sum = (cantPrev != null ? cantPrev : 0.0) + item.cantidad;
                        nuevosAgrupadosCant.put(clave, sum);
                    }
                }

                Map<String, Object> updateMap = new HashMap<>();
                int creados = 0;
                int actualizados = 0;

                for (String clave : ordenClavesNuevas) {
                    Double cantN = nuevosAgrupadosCant.get(clave);
                    double cantNueva = cantN != null ? cantN : 0.0;
                    String nomNuevo = nuevosAgrupadosNombre.get(clave);
                    String uniNueva = nuevosAgrupadosUnidad.get(clave);
                    String catNueva = nuevosAgrupadosCategoria.get(clave);

                    if (existPushIds.containsKey(clave)) {
                        String pushId = existPushIds.get(clave);
                        Double actualC = existCantidades.get(clave);
                        double actualCant = actualC != null ? actualC : 0.0;
                        double totalCant = actualCant + cantNueva;

                        updateMap.put(pushId + "/cantidad", numeroParaFirebase(totalCant));

                        String existCat = existCategorias.get(clave);
                        if (esCategoriaGenerica(existCat) && !esCategoriaGenerica(catNueva)) {
                            updateMap.put(pushId + "/categoria", catNueva);
                        }
                        actualizados++;
                    } else {
                        String newPushId = neveraRef.push().getKey();
                        if (newPushId != null) {
                            String finalCat = esCategoriaGenerica(catNueva) ? clasificarCategoria(nomNuevo) : catNueva;
                            Map<String, Object> itemMap = new HashMap<>();
                            itemMap.put("nombre", capitalizar(nomNuevo));
                            itemMap.put("cantidad", numeroParaFirebase(cantNueva));
                            itemMap.put("unidad", uniNueva);
                            itemMap.put("categoria", finalCat);

                            updateMap.put(newPushId, itemMap);

                            existPushIds.put(clave, newPushId);
                            existCantidades.put(clave, cantNueva);
                            existCategorias.put(clave, finalCat);
                            creados++;
                        }
                    }
                }

                if (!updateMap.isEmpty()) {
                    final int fCreados = creados;
                    final int fActualizados = actualizados;
                    neveraRef.updateChildren(updateMap)
                            .addOnSuccessListener(aVoid -> {
                                if (cb != null) cb.onSuccess(fCreados, fActualizados);
                            })
                            .addOnFailureListener(e -> {
                                if (cb != null) cb.onError(e);
                            });
                } else {
                    if (cb != null) cb.onSuccess(0, 0);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (cb != null) cb.onError(error.toException());
            }
        });
    }

    public static boolean consolidarDuplicados(DataSnapshot snapshot, DatabaseReference neveraRef) {
        if (snapshot == null || !snapshot.exists() || neveraRef == null) return false;

        Map<String, List<DataSnapshot>> grupos = new HashMap<>();
        List<String> ordenClaves = new ArrayList<>();

        for (DataSnapshot child : snapshot.getChildren()) {
            String nom = child.child("nombre").getValue(String.class);
            String uni = child.child("unidad").getValue(String.class);

            if (nom == null || nom.trim().isEmpty()) continue;

            String clave = normalizarClave(nom) + "|" + normalizarUnidad(uni);
            List<DataSnapshot> list = grupos.computeIfAbsent(clave, k -> new ArrayList<>());
            list.add(child);
            if (!ordenClaves.contains(clave)) {
                ordenClaves.add(clave);
            }
        }

        Map<String, Object> updateMap = new HashMap<>();
        boolean huboCambios = false;

        for (String clave : ordenClaves) {
            List<DataSnapshot> items = grupos.get(clave);
            if (items == null || items.isEmpty()) continue;

            DataSnapshot primero = items.get(0);
            String primeroPushId = primero.getKey();
            String primeroNom = primero.child("nombre").getValue(String.class);
            String primeroCat = primero.child("categoria").getValue(String.class);
            double totalCant = aNumero(primero.child("cantidad").getValue());

            if (items.size() > 1) {
                huboCambios = true;
                for (int i = 1; i < items.size(); i++) {
                    DataSnapshot aux = items.get(i);
                    totalCant += aNumero(aux.child("cantidad").getValue());
                    updateMap.put(aux.getKey(), null);

                    String auxCat = aux.child("categoria").getValue(String.class);
                    if (esCategoriaGenerica(primeroCat) && !esCategoriaGenerica(auxCat)) {
                        primeroCat = auxCat;
                    }
                }
                updateMap.put(primeroPushId + "/cantidad", numeroParaFirebase(totalCant));
            }

            String capNombre = capitalizar(primeroNom);
            if (!capNombre.equals(primeroNom)) {
                updateMap.put(primeroPushId + "/nombre", capNombre);
                huboCambios = true;
            }

            String finalCat = primeroCat;
            if (esCategoriaGenerica(finalCat)) {
                finalCat = clasificarCategoria(primeroNom);
            }
            if (!finalCat.equals(primeroCat)) {
                updateMap.put(primeroPushId + "/categoria", finalCat);
                huboCambios = true;
            }
        }

        if (huboCambios && !updateMap.isEmpty()) {
            neveraRef.updateChildren(updateMap);
            return true;
        }

        return false;
    }
}

package com.example.appproyecto;

import com.google.firebase.database.DataSnapshot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RecipeModel {
    public String id;
    public String nombre;
    public int tiempoMinutos;
    public String dificultad;
    public int personas;
    public int imagenResId;
    public boolean esVegetariana;
    public boolean esRapida;
    public List<RecipeIngredient> ingredientes;
    public List<String> pasos;
    public boolean esIa;
    public String q;
    public String q2;
    public String q3;

    public String imagenUrl = "";
    public String autor = "";
    public String pagina = "";
    public long fecha = 0L;
    public long orden = 0L;
    public boolean noImage = false;

    public RecipeModel(String id, String nombre, int tiempoMinutos, String dificultad, int personas, int imagenResId, boolean esVegetariana, List<RecipeIngredient> ingredientes, List<String> pasos) {
        this(id, nombre, tiempoMinutos, dificultad, personas, imagenResId, esVegetariana, ingredientes, pasos, false, "", "", "");
    }

    public RecipeModel(String id, String nombre, int tiempoMinutos, String dificultad, int personas, int imagenResId, boolean esVegetariana, List<RecipeIngredient> ingredientes, List<String> pasos, boolean esIa, String q, String q2, String q3) {
        this.id = id != null ? id : "";
        this.nombre = nombre != null ? nombre : "";
        this.tiempoMinutos = tiempoMinutos;
        this.dificultad = dificultad != null ? dificultad : "Fácil";
        this.personas = personas;
        this.imagenResId = imagenResId;
        this.esVegetariana = esVegetariana;
        this.esRapida = tiempoMinutos <= 20;
        this.ingredientes = ingredientes != null ? ingredientes : new ArrayList<>();
        this.pasos = pasos != null ? pasos : new ArrayList<>();
        this.esIa = esIa;
        this.q = q != null ? q : "";
        this.q2 = q2 != null ? q2 : "";
        this.q3 = q3 != null ? q3 : "";
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id != null ? id : "");
        map.put("nombre", nombre != null ? nombre : "");
        map.put("tiempoMinutos", tiempoMinutos);
        map.put("dificultad", dificultad != null ? dificultad : "Fácil");
        map.put("personas", personas);
        map.put("imagenResId", imagenResId);
        map.put("esVegetariana", esVegetariana);
        map.put("esRapida", esRapida);
        map.put("esIa", esIa);
        map.put("q", q != null ? q : "");
        map.put("q2", q2 != null ? q2 : "");
        map.put("q3", q3 != null ? q3 : "");
        map.put("imagenUrl", imagenUrl != null ? imagenUrl : "");
        map.put("autor", autor != null ? autor : "");
        map.put("pagina", pagina != null ? pagina : "");
        map.put("fecha", fecha > 0 ? fecha : System.currentTimeMillis());
        map.put("orden", orden != 0 ? orden : -System.currentTimeMillis());
        map.put("noImage", noImage);

        List<Map<String, String>> ingList = new ArrayList<>();
        if (ingredientes != null) {
            for (RecipeIngredient ing : ingredientes) {
                Map<String, String> ingMap = new HashMap<>();
                ingMap.put("nombre", ing.nombre != null ? ing.nombre : "");
                ingMap.put("cantidadRequerida", ing.cantidadRequerida != null ? ing.cantidadRequerida : "");
                ingList.add(ingMap);
            }
        }
        map.put("ingredientes", ingList);

        map.put("pasos", pasos != null ? pasos : new ArrayList<>());
        return map;
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id != null ? id : "");
            json.put("nombre", nombre != null ? nombre : "");
            json.put("tiempoMinutos", tiempoMinutos);
            json.put("dificultad", dificultad != null ? dificultad : "Fácil");
            json.put("personas", personas);
            json.put("imagenResId", imagenResId);
            json.put("esVegetariana", esVegetariana);
            json.put("esRapida", esRapida);
            json.put("esIa", esIa);
            json.put("q", q != null ? q : "");
            json.put("q2", q2 != null ? q2 : "");
            json.put("q3", q3 != null ? q3 : "");
            json.put("imagenUrl", imagenUrl != null ? imagenUrl : "");
            json.put("autor", autor != null ? autor : "");
            json.put("pagina", pagina != null ? pagina : "");
            json.put("fecha", fecha);
            json.put("orden", orden);
            json.put("noImage", noImage);

            JSONArray ingArr = new JSONArray();
            if (ingredientes != null) {
                for (RecipeIngredient ing : ingredientes) {
                    JSONObject ingObj = new JSONObject();
                    ingObj.put("nombre", ing.nombre != null ? ing.nombre : "");
                    ingObj.put("cantidadRequerida", ing.cantidadRequerida != null ? ing.cantidadRequerida : "");
                    ingArr.put(ingObj);
                }
            }
            json.put("ingredientes", ingArr);

            JSONArray pasosArr = new JSONArray();
            if (pasos != null) {
                for (String paso : pasos) {
                    pasosArr.put(paso != null ? paso : "");
                }
            }
            json.put("pasos", pasosArr);

        } catch (JSONException e) {
            e.printStackTrace();
        }
        return json;
    }

    public static RecipeModel fromJson(JSONObject json) {
        if (json == null) return null;
        try {
            String id = json.optString("id", "");
            String nombre = json.optString("nombre", "");
            int tiempoMinutos = json.optInt("tiempoMinutos", 20);
            String dificultad = json.optString("dificultad", "Fácil");
            int personas = json.optInt("personas", 2);
            int imagenResId = json.optInt("imagenResId", 0);
            boolean esVegetariana = json.optBoolean("esVegetariana", false);
            boolean esIa = json.optBoolean("esIa", false);
            String q = json.optString("q", "");
            String q2 = json.optString("q2", "");
            String q3 = json.optString("q3", "");

            List<RecipeIngredient> ingredientes = new ArrayList<>();
            JSONArray ingArr = json.optJSONArray("ingredientes");
            if (ingArr != null) {
                for (int i = 0; i < ingArr.length(); i++) {
                    JSONObject ingObj = ingArr.getJSONObject(i);
                    String n = ingObj.optString("nombre", "");
                    String c = ingObj.optString("cantidadRequerida", "");
                    ingredientes.add(new RecipeIngredient(n, c));
                }
            }

            List<String> pasos = new ArrayList<>();
            JSONArray pasosArr = json.optJSONArray("pasos");
            if (pasosArr != null) {
                for (int i = 0; i < pasosArr.length(); i++) {
                    pasos.add(pasosArr.getString(i));
                }
            }

            RecipeModel model = new RecipeModel(id, nombre, tiempoMinutos, dificultad, personas, imagenResId, esVegetariana, ingredientes, pasos, esIa, q, q2, q3);
            model.imagenUrl = json.optString("imagenUrl", "");
            model.autor = json.optString("autor", "");
            model.pagina = json.optString("pagina", "");
            model.fecha = json.optLong("fecha", 0L);
            model.orden = json.optLong("orden", 0L);
            model.noImage = json.optBoolean("noImage", false);
            return model;
        } catch (JSONException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static RecipeModel fromDataSnapshot(DataSnapshot snapshot) {
        if (snapshot == null || !snapshot.exists()) return null;
        try {
            String id = snapshot.child("id").getValue(String.class);
            if (id == null || id.isEmpty()) {
                id = snapshot.getKey();
            }
            String nombre = snapshot.child("nombre").getValue(String.class);
            if (nombre == null || nombre.trim().isEmpty()) return null;

            Long tiempoObj = snapshot.child("tiempoMinutos").getValue(Long.class);
            int tiempoMinutos = tiempoObj != null ? tiempoObj.intValue() : 20;

            String dificultad = snapshot.child("dificultad").getValue(String.class);
            if (dificultad == null) dificultad = "Fácil";

            Long personasObj = snapshot.child("personas").getValue(Long.class);
            int personas = personasObj != null ? personasObj.intValue() : 2;

            Long imgResObj = snapshot.child("imagenResId").getValue(Long.class);
            int imagenResId = imgResObj != null ? imgResObj.intValue() : 0;

            Boolean vegObj = snapshot.child("esVegetariana").getValue(Boolean.class);
            boolean esVegetariana = vegObj != null && vegObj;

            Boolean iaObj = snapshot.child("esIa").getValue(Boolean.class);
            boolean esIa = (iaObj != null && iaObj) || (id != null && id.startsWith("ia_"));

            String q = snapshot.child("q").getValue(String.class);
            String q2 = snapshot.child("q2").getValue(String.class);
            String q3 = snapshot.child("q3").getValue(String.class);

            String imagenUrl = snapshot.child("imagenUrl").getValue(String.class);
            String autor = snapshot.child("autor").getValue(String.class);
            String pagina = snapshot.child("pagina").getValue(String.class);

            Long fechaObj = snapshot.child("fecha").getValue(Long.class);
            long fecha = fechaObj != null ? fechaObj : 0L;

            Long ordenObj = snapshot.child("orden").getValue(Long.class);
            long orden = ordenObj != null ? ordenObj : 0L;

            Boolean noImgObj = snapshot.child("noImage").getValue(Boolean.class);
            boolean noImage = noImgObj != null && noImgObj;

            List<RecipeIngredient> ingredientes = new ArrayList<>();
            DataSnapshot ingSnap = snapshot.child("ingredientes");
            if (ingSnap.exists()) {
                for (DataSnapshot child : ingSnap.getChildren()) {
                    String n = child.child("nombre").getValue(String.class);
                    String c = child.child("cantidadRequerida").getValue(String.class);
                    if (n != null && !n.trim().isEmpty()) {
                        ingredientes.add(new RecipeIngredient(n, c != null ? c : ""));
                    }
                }
            }

            List<String> pasos = new ArrayList<>();
            DataSnapshot pasosSnap = snapshot.child("pasos");
            if (pasosSnap.exists()) {
                for (DataSnapshot child : pasosSnap.getChildren()) {
                    String p = child.getValue(String.class);
                    if (p != null && !p.trim().isEmpty()) {
                        pasos.add(p);
                    }
                }
            }

            RecipeModel model = new RecipeModel(id, nombre, tiempoMinutos, dificultad, personas, imagenResId, esVegetariana, ingredientes, pasos, esIa, q, q2, q3);
            model.imagenUrl = imagenUrl != null ? imagenUrl : "";
            model.autor = autor != null ? autor : "";
            model.pagina = pagina != null ? pagina : "";
            model.fecha = fecha;
            model.orden = orden;
            model.noImage = noImage;
            return model;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static class RecipeIngredient {
        public String nombre;
        public String cantidadRequerida;

        public RecipeIngredient(String nombre, String cantidadRequerida) {
            this.nombre = nombre;
            this.cantidadRequerida = cantidadRequerida;
        }

        public String getNormalizedName() {
            if (nombre == null) return "";
            String n = Normalizer.normalize(nombre.toLowerCase().trim(), Normalizer.Form.NFD);
            return n.replaceAll("[\\p{InCombiningDiacriticalMarks}]", "");
        }
    }
}

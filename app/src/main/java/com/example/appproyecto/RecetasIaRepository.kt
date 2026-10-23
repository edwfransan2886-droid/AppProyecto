package com.example.appproyecto

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

object RecetasIaRepository {

    private const val TAG = "RecetasIA"

    fun calcularFirmaNevera(ingredientes: List<String>): String {
        return ingredientes
            .map { NeveraUtils.normalizarClave(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(40)
            .sorted()
            .joinToString(",")
    }

    suspend fun recuperarRecetasDePlanesYFavoritos(uid: String) = withContext(Dispatchers.IO) {
        val rootRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid)
        val recetasIaRef = rootRef.child("recetas_ia")

        val iaSnapshot = recetasIaRef.getSnapshot()
        val existingIds = mutableSetOf<String>()
        if (iaSnapshot != null && iaSnapshot.exists()) {
            for (child in iaSnapshot.children) {
                val key = child.key ?: continue
                existingIds.add(key)
            }
        }

        // 1. Inspect Planes
        val planesSnap = rootRef.child("planes").getSnapshot()
        if (planesSnap != null && planesSnap.exists()) {
            for (child in planesSnap.children) {
                val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
                val esIa = child.child("esIa").getValue(Boolean::class.java) ?: id.startsWith("ia_")
                if (esIa && !existingIds.contains(id)) {
                    val recipeJson = child.child("recipeJson").getValue(String::class.java)
                    var model: RecipeModel? = null
                    if (!recipeJson.isNullOrBlank()) {
                        try {
                            model = RecipeModel.fromJson(JSONObject(recipeJson))
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parseando recipeJson de planes: ${e.message}")
                        }
                    }
                    if (model == null) {
                        val nombre = child.child("nombre").getValue(String::class.java) ?: "Receta IA"
                        model = RecipeModel(id, nombre, 25, "Fácil", 2, 0, false, emptyList(), emptyList(), true, "", "", "")
                    }
                    model.fecha = System.currentTimeMillis()
                    model.orden = -model.fecha
                    recetasIaRef.child(model.id).setValueAsync(model.toMap())
                    existingIds.add(model.id)
                    Log.d(TAG, "Receta recuperada de planes a historial IA: ${model.nombre}")
                }
            }
        }

        // 2. Inspect Favoritos
        val favsSnap = rootRef.child("favoritos").getSnapshot()
        if (favsSnap != null && favsSnap.exists()) {
            for (child in favsSnap.children) {
                val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
                val esIa = child.child("esIa").getValue(Boolean::class.java) ?: id.startsWith("ia_")
                if (esIa && !existingIds.contains(id)) {
                    val recipeJson = child.child("recipeJson").getValue(String::class.java)
                    var model: RecipeModel? = null
                    if (!recipeJson.isNullOrBlank()) {
                        try {
                            model = RecipeModel.fromJson(JSONObject(recipeJson))
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parseando recipeJson de favoritos: ${e.message}")
                        }
                    }
                    if (model == null) {
                        val nombre = child.child("nombre").getValue(String::class.java) ?: "Receta IA"
                        model = RecipeModel(id, nombre, 25, "Fácil", 2, 0, false, emptyList(), emptyList(), true, "", "", "")
                    }
                    model.fecha = System.currentTimeMillis()
                    model.orden = -model.fecha
                    recetasIaRef.child(model.id).setValueAsync(model.toMap())
                    existingIds.add(model.id)
                    Log.d(TAG, "Receta recuperada de favoritos a historial IA: ${model.nombre}")
                }
            }
        }
    }

    suspend fun obtenerHistorialRecetasIa(uid: String): List<RecipeModel> = withContext(Dispatchers.IO) {
        recuperarRecetasDePlanesYFavoritos(uid)

        val recetasIaRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("recetas_ia")
        val snapshot = recetasIaRef.getSnapshot() ?: return@withContext emptyList()

        val list = mutableListOf<RecipeModel>()
        for (child in snapshot.children) {
            val key = child.key ?: continue
            // Skip non-recipe metadata nodes if any
            if (key == "lista" || key == "pasos" || key == "imagenes_v3") continue

            val model = RecipeModel.fromDataSnapshot(child)
            if (model != null && model.nombre.isNotBlank()) {
                list.add(model)
            }
        }

        // Sort newest first
        list.sortByDescending { if (it.fecha > 0) it.fecha else 0L }
        list
    }

    suspend fun obtenerRecetasIa(
        uid: String,
        ingredientesNevera: List<String>,
        forceRefresh: Boolean = false
    ): List<RecipeModel>? = withContext(Dispatchers.IO) {
        val ingFirma = calcularFirmaNevera(ingredientesNevera)
        if (ingFirma.isBlank()) {
            return@withContext obtenerHistorialRecetasIa(uid)
        }

        // First recover any missing recipes from planes/favoritos
        recuperarRecetasDePlanesYFavoritos(uid)

        // Read active dietary preferences
        val prefRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("preferencias")
        val prefSnapshot = prefRef.getSnapshot()
        val activePrefs = mutableListOf<String>()
        if (prefSnapshot != null && prefSnapshot.exists()) {
            for (child in prefSnapshot.children) {
                val key = child.key ?: continue
                val valObj = child.value
                val isTrue = if (valObj is Boolean) valObj else valObj?.toString() == "true"
                if (isTrue) {
                    activePrefs.add(key)
                }
            }
        }

        // If NOT forceRefresh, load current cumulative history directly!
        if (!forceRefresh) {
            val historial = obtenerHistorialRecetasIa(uid)
            if (historial.isNotEmpty()) {
                Log.d(TAG, "Recetas IA cargadas del historial acumulativo (${historial.size} recetas)")
                return@withContext historial
            }
        }

        Log.d(TAG, "Generando nuevas recetas con Gemini IA para ingredientes: $ingFirma")

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            val props = JSONObject().apply {
                put("r", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("n", JSONObject().apply { put("type", "STRING") })
                            put("t", JSONObject().apply { put("type", "INTEGER") })
                            put("d", JSONObject().apply {
                                put("type", "STRING")
                                put("enum", JSONArray().put("Fácil").put("Media").put("Difícil"))
                            })
                            put("p", JSONObject().apply { put("type", "INTEGER") })
                            put("v", JSONObject().apply { put("type", "BOOLEAN") })
                            put("i", JSONObject().apply {
                                put("type", "ARRAY")
                                put("items", JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", JSONObject().apply {
                                        put("n", JSONObject().apply { put("type", "STRING") })
                                        put("c", JSONObject().apply { put("type", "STRING") })
                                    })
                                    put("required", JSONArray().put("n").put("c"))
                                })
                            })
                        })
                        put("required", JSONArray().put("n").put("t").put("d").put("p").put("v").put("i"))
                    })
                })
            }
            put("properties", props)
            put("required", JSONArray().put("r"))
        }

        val prefPrompt = if (activePrefs.isNotEmpty()) {
            " Restricciones/preferencias alimentarias OBLIGATORIAS: ${activePrefs.joinToString(", ")}. Asegúrate de que TODAS las recetas sugeridas cumplan strictly con estas restricciones."
        } else {
            ""
        }

        val prompt = "Nevera: $ingFirma.$prefPrompt Sugiere 5 recetas caseras colombianas variadas usando sobre todo esos ingredientes (máx. 3 faltantes por receta). Ingredientes en español, singular, genéricos. No incluyas sal, pimienta, agua ni aceite."

        val jsonResponse = GeminiClient.generarTexto(
            prompt = prompt,
            responseSchema = schema,
            maxOutputTokens = 1200
        ) ?: return@withContext obtenerHistorialRecetasIa(uid)

        val newRecipes = parsearRespuestaLista(jsonResponse)
        if (newRecipes.isNotEmpty()) {
            val userIaRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("recetas_ia")
            val baseTime = System.currentTimeMillis()
            var countOffset = 0
            for (recipe in newRecipes) {
                recipe.fecha = baseTime + countOffset
                recipe.orden = -recipe.fecha
                userIaRef.child(recipe.id).setValueAsync(recipe.toMap())
                countOffset++
            }
        }

        // Return updated cumulative history
        obtenerHistorialRecetasIa(uid)
    }

    suspend fun obtenerPasosReceta(
        uid: String,
        receta: RecipeModel
    ): List<String>? = withContext(Dispatchers.IO) {
        if (receta.pasos != null && receta.pasos.isNotEmpty()) {
            return@withContext receta.pasos
        }

        val recetaRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("recetas_ia").child(receta.id)

        val snapshot = recetaRef.getSnapshot()
        if (snapshot != null && snapshot.exists()) {
            val pasosSnap = snapshot.child("pasos")
            if (pasosSnap.exists()) {
                val pasosList = mutableListOf<String>()
                for (child in pasosSnap.children) {
                    val paso = child.getValue(String::class.java)
                    if (!paso.isNullOrBlank()) {
                        pasosList.add(paso)
                    }
                }
                if (pasosList.isNotEmpty()) {
                    Log.d(TAG, "Pasos reusados de Firebase para receta: ${receta.id}")
                    receta.pasos = pasosList
                    return@withContext pasosList
                }
            }
        }

        Log.d(TAG, "Generando pasos con Gemini IA para receta: ${receta.id}")

        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("s", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply { put("type", "STRING") })
                })
            })
            put("required", JSONArray().put("s"))
        }

        val ingStr = receta.ingredientes.joinToString(", ") { "${it.nombre} ${it.cantidadRequerida}".trim() }
        val prompt = "Receta: ${receta.nombre}. Ingredientes: $ingStr. Escribe entre 4 y 8 pasos cortos y concretos en español."

        val jsonResponse = GeminiClient.generarTexto(
            prompt = prompt,
            responseSchema = schema,
            maxOutputTokens = 500
        ) ?: return@withContext null

        val pasos = parsearRespuestaPasos(jsonResponse)
        if (pasos.isNotEmpty()) {
            receta.pasos = pasos
            recetaRef.child("pasos").setValueAsync(pasos)
        }

        pasos
    }

    fun eliminarRecetaDeHistorial(uid: String, recetaId: String) {
        if (uid.isNotBlank() && recetaId.isNotBlank()) {
            FirebaseDatabase.getInstance().getReference("usuarios")
                .child(uid)
                .child("recetas_ia")
                .child(recetaId)
                .removeValue()
        }
    }

    private fun parsearRespuestaLista(jsonStr: String): List<RecipeModel> {
        val list = mutableListOf<RecipeModel>()
        try {
            val root = JSONObject(jsonStr)
            val rArray = root.optJSONArray("r") ?: return emptyList()

            for (i in 0 until rArray.length()) {
                val obj = rArray.getJSONObject(i)
                val nombre = obj.optString("n", "").trim()
                if (nombre.isBlank()) continue

                val tiempo = obj.optInt("t", 20)
                val dificultad = obj.optString("d", "Fácil")
                val personas = obj.optInt("p", 2)
                val esVeg = obj.optBoolean("v", false)
                val q = obj.optString("q", "")
                val q2 = obj.optString("q2", "")
                val q3 = obj.optString("q3", "")

                val ingArray = obj.optJSONArray("i")
                val ingredientes = mutableListOf<RecipeModel.RecipeIngredient>()
                if (ingArray != null) {
                    for (j in 0 until ingArray.length()) {
                        val ingObj = ingArray.getJSONObject(j)
                        val ingNombre = ingObj.optString("n", "").trim()
                        val ingCant = ingObj.optString("c", "").trim()
                        if (ingNombre.isNotBlank()) {
                            ingredientes.add(RecipeModel.RecipeIngredient(ingNombre, ingCant))
                        }
                    }
                }

                if (ingredientes.size < 2) continue

                val idNorm = NeveraUtils.normalizarClave(nombre).replace(" ", "_")
                val id = "ia_$idNorm"

                val recipe = RecipeModel(
                    id,
                    nombre,
                    tiempo,
                    dificultad,
                    personas,
                    0,
                    esVeg,
                    ingredientes,
                    emptyList(),
                    true,
                    q,
                    q2,
                    q3
                )
                recipe.fecha = System.currentTimeMillis()
                recipe.orden = -recipe.fecha
                list.add(recipe)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando respuesta de lista: ${e.message}")
        }
        return list
    }

    private fun parsearRespuestaPasos(jsonStr: String): List<String> {
        val list = mutableListOf<String>()
        try {
            val root = JSONObject(jsonStr)
            val sArray = root.optJSONArray("s") ?: return emptyList()

            for (i in 0 until sArray.length()) {
                val paso = sArray.optString(i, "").trim()
                if (paso.isNotBlank()) {
                    list.add(paso)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando respuesta de pasos: ${e.message}")
        }
        return list
    }

    private suspend fun DatabaseReference.getSnapshot(): DataSnapshot? = suspendCancellableCoroutine { cont ->
        this.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (cont.isActive) cont.resume(snapshot)
            }
            override fun onCancelled(error: DatabaseError) {
                if (cont.isActive) cont.resume(null)
            }
        })
    }

    private suspend fun DatabaseReference.setValueAsync(value: Any?): Boolean = suspendCancellableCoroutine { cont ->
        this.setValue(value).addOnCompleteListener { task ->
            if (cont.isActive) cont.resume(task.isSuccessful)
        }
    }
}

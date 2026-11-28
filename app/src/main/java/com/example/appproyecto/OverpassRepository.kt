package com.example.appproyecto

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit

object OverpassRepository {

    private val SERVERS = listOf(
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )

    private const val PREF_NAME = "overpass_cache"
    private const val CACHE_DURATION_MS = 7 * 24 * 60 * 60 * 1000L // 7 days

    private val forbiddenRegex = Regex("\\b(billar|cancha|gimnasio|discoteca|bar|estadero|licorera)\\b", RegexOption.IGNORE_CASE)

    private val overpassClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    data class StoreItem(
        val id: Long,
        val name: String,
        val type: String,
        val rawType: String,
        val address: String?,
        val lat: Double,
        val lon: Double,
        var distanceMeters: Float = 0f
    )

    fun isInAguachica(lat: Double, lon: Double): Boolean {
        return (lat in 8.27..8.35) && (lon in -73.66..-73.57)
    }

    private fun clearLegacyCacheIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("v3_cache_cleared_v2", false)) {
            val editor = prefs.edit()
            for (key in prefs.all.keys) {
                if (key.startsWith("cache_") || key.startsWith("time_") || key.startsWith("v2_cache_") || key.startsWith("v2_time_")) {
                    editor.remove(key)
                }
            }
            editor.putBoolean("v3_cache_cleared_v2", true)
            editor.apply()
            Log.d("TiendasPerf", "Migración de caché ejecutada: cachés antiguas eliminadas.")
        }
    }

    fun loadLocalAssetStores(context: Context): List<StoreItem> {
        try {
            context.assets.open("tiendas_aguachica.json").use { inputStream ->
                val jsonStr = inputStream.bufferedReader().use { it.readText() }
                val parsed = parseOverpassJson(jsonStr)
                Log.d("TiendasPerf", "Tiendas parseadas del asset local: ${parsed.size}")
                return parsed
            }
        } catch (e: Exception) {
            Log.e("TiendasPerf", "Error leyendo tiendas_aguachica.json de assets: ${e.message}")
            return emptyList()
        }
    }

    suspend fun fetchStores(
        context: Context,
        lat: Double,
        lon: Double,
        userAgent: String,
        onLocalLoaded: ((List<StoreItem>) -> Unit)? = null
    ): List<StoreItem> = withContext(Dispatchers.IO) {
        clearLegacyCacheIfNeeded(context)

        val inAguachica = isInAguachica(lat, lon)
        var localAssetStores = emptyList<StoreItem>()

        // 1. Offline-first: if in Aguachica, ALWAYS load asset stores first!
        if (inAguachica) {
            val t0 = System.currentTimeMillis()
            localAssetStores = loadLocalAssetStores(context)
            val tLocal = System.currentTimeMillis() - t0
            Log.d("TiendasPerf", "Cargar tiendas locales (asset): $tLocal ms (${localAssetStores.size} tiendas)")
            if (localAssetStores.isNotEmpty()) {
                onLocalLoaded?.invoke(localAssetStores)
            }
        }

        // 2. Check 7-day cache by zone (~1 km)
        val latRounded = String.format(Locale.US, "%.2f", lat)
        val lonRounded = String.format(Locale.US, "%.2f", lon)
        val cacheKey = "cache_zone_${latRounded}_${lonRounded}"
        val timeKey = "time_zone_${latRounded}_${lonRounded}"

        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cachedJson = prefs.getString(cacheKey, null)
        val cachedTime = prefs.getLong(timeKey, 0L)
        val now = System.currentTimeMillis()

        val isCacheValid = cachedJson != null && (now - cachedTime < CACHE_DURATION_MS)

        if (isCacheValid) {
            try {
                val cachedList = parseOverpassJson(cachedJson!!)
                Log.d("TiendasPerf", "Tiendas de caché (válida 7 días): ${cachedList.size}")
                if (cachedList.isNotEmpty()) {
                    val merged = mergeStores(localAssetStores, cachedList)
                    Log.d("TiendasPerf", "Tiendas después de fusión (asset + caché): ${merged.size}")
                    return@withContext merged
                }
            } catch (e: Exception) {
                // Ignore corrupted cache
            }
        }

        // 3. Parallel Network Query
        val query = buildBboxQuery(lat, lon)
        try {
            val netJson = fetchFromNetworkParallel(query, userAgent)
            val netList = parseOverpassJson(netJson)
            Log.d("TiendasPerf", "Tiendas de red: ${netList.size}")

            if (netList.isNotEmpty()) {
                prefs.edit().apply {
                    putString(cacheKey, netJson)
                    putLong(timeKey, now)
                    apply()
                }
            }

            val merged = mergeStores(localAssetStores, netList)
            Log.d("TiendasPerf", "Tiendas después de fusión (asset + red): ${merged.size}")
            return@withContext merged

        } catch (e: Exception) {
            Log.w("Overpass", "Falló la consulta de red paralela: ${e.message}")

            // If in Aguachica and network fails, return local asset stores
            if (inAguachica && localAssetStores.isNotEmpty()) {
                Log.d("TiendasPerf", "Retornando tiendas de asset por fallo de red: ${localAssetStores.size}")
                return@withContext localAssetStores
            }

            // Fallback to expired cache if available and not empty
            if (cachedJson != null) {
                try {
                    val fallbackList = parseOverpassJson(cachedJson)
                    if (fallbackList.isNotEmpty()) {
                        val merged = mergeStores(localAssetStores, fallbackList)
                        return@withContext merged
                    }
                } catch (ignored: Exception) {}
            }

            if (localAssetStores.isNotEmpty()) {
                return@withContext localAssetStores
            }

            throw e
        }
    }

    private fun mergeStores(listA: List<StoreItem>, listB: List<StoreItem>): List<StoreItem> {
        val map = LinkedHashMap<String, StoreItem>()
        for (item in listA) {
            map[item.id.toString()] = item
        }
        for (item in listB) {
            val key = item.id.toString()
            if (!map.containsKey(key)) {
                map[key] = item
            }
        }
        return map.values.toList()
    }

    private fun buildBboxQuery(lat: Double, lon: Double): String {
        val deltaLat = 0.04
        val deltaLon = 0.04
        val s = String.format(Locale.US, "%.4f", lat - deltaLat)
        val w = String.format(Locale.US, "%.4f", lon - deltaLon)
        val n = String.format(Locale.US, "%.4f", lat + deltaLat)
        val e = String.format(Locale.US, "%.4f", lon + deltaLon)

        return "[out:json][timeout:10];\n" +
                "(\n" +
                "  node[\"shop\"~\"^(supermarket|convenience|greengrocer|butcher|grocery|bakery|deli|seafood|dairy|frozen_food|general|mall|department_store)$\"][!\"leisure\"][!\"sport\"]($s,$w,$n,$e);\n" +
                "  way[\"shop\"~\"^(supermarket|convenience|greengrocer|butcher|grocery|bakery|deli|seafood|dairy|frozen_food|general|mall|department_store)$\"][!\"leisure\"][!\"sport\"]($s,$w,$n,$e);\n" +
                "  node[\"amenity\"=\"marketplace\"][!\"leisure\"][!\"sport\"]($s,$w,$n,$e);\n" +
                "  way[\"amenity\"=\"marketplace\"][!\"leisure\"][!\"sport\"]($s,$w,$n,$e);\n" +
                ");\n" +
                "out center qt 150;"
    }

    private suspend fun fetchFromNetworkParallel(query: String, userAgent: String): String = withContext(Dispatchers.IO) {
        val startNet = System.currentTimeMillis()
        val mediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
        val bodyContent = "data=" + URLEncoder.encode(query, "UTF-8")

        val channel = Channel<Pair<String, String>>(Channel.CONFLATED)
        val jobs = SERVERS.map { url ->
            launch {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", userAgent)
                        .post(bodyContent.toRequestBody(mediaType))
                        .build()
                    overpassClient.newCall(req).execute().use { response ->
                        if (response.isSuccessful) {
                            val bodyStr = response.body?.string()
                            if (bodyStr != null && bodyStr.contains("\"elements\"")) {
                                val root = JSONObject(bodyStr)
                                val elements = root.optJSONArray("elements")
                                // Si el servidor reporta error interno ("remark"), no se toma como respuesta válida
                                val remark = root.optString("remark", "").lowercase(Locale.ROOT)
                                val serverError = remark.contains("error") || remark.contains("timed out")
                                // Una respuesta válida SIN tiendas también cuenta (zona sin tiendas registradas)
                                if (elements != null && !serverError) {
                                    channel.trySend(Pair(url, bodyStr))
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("Overpass", "Servidor $url falló: ${e.message}")
                }
            }
        }

        val winner = withTimeoutOrNull(10000L) {
            channel.receive()
        }

        jobs.forEach { it.cancel() }

        if (winner != null) {
            val tNet = System.currentTimeMillis() - startNet
            Log.d("TiendasPerf", "Respuesta de red: $tNet ms")
            return@withContext winner.second
        } else {
            throw IOException("Todos los servidores Overpass fallaron o expiró el tiempo de espera.")
        }
    }

    fun parseOverpassJson(jsonStr: String): List<StoreItem> {
        val list = mutableListOf<StoreItem>()
        try {
            val root = JSONObject(jsonStr)
            val elements = root.optJSONArray("elements") ?: return list
            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val id = el.optLong("id", 0L)
                val tags = el.optJSONObject("tags")

                var lat = el.optDouble("lat", Double.NaN)
                var lon = el.optDouble("lon", Double.NaN)

                if (lat.isNaN() || lon.isNaN()) {
                    val center = el.optJSONObject("center")
                    if (center != null) {
                        lat = center.optDouble("lat", Double.NaN)
                        lon = center.optDouble("lon", Double.NaN)
                    }
                }

                if (lat.isNaN() || lon.isNaN()) continue

                val rawName = if (tags?.has("name") == true) tags.getString("name") else null
                if (rawName.isNullOrBlank()) continue

                val normalizedName = normalizeString(rawName)
                if (forbiddenRegex.containsMatchIn(normalizedName)) continue

                val shop = tags?.optString("shop", "") ?: ""
                val amenity = tags?.optString("amenity", "") ?: ""

                val mappedType = mapShopType(shop, amenity)

                val street = if (tags?.has("addr:street") == true) tags.getString("addr:street") else null
                val houseNumber = if (tags?.has("addr:housenumber") == true) tags.getString("addr:housenumber") else null
                val address = if (!street.isNullOrBlank()) {
                    if (!houseNumber.isNullOrBlank()) "$street #$houseNumber" else street
                } else null

                list.add(StoreItem(id, rawName, mappedType, shop.ifEmpty { amenity }, address, lat, lon))
            }
            Log.d("TiendasPerf", "Tiendas después de filtro de nombre: ${list.size}")
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private fun normalizeString(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return "\\p{InCombiningDiacriticalMarks}+".toRegex().replace(normalized, "").lowercase(Locale.ROOT)
    }

    private fun mapShopType(shop: String, amenity: String): String {
        return when {
            shop == "supermarket" || shop == "mall" || shop == "department_store" -> "Supermercado"
            shop == "convenience" || shop == "grocery" || shop == "general" -> "Tienda de barrio"
            shop == "butcher" -> "Carnicería"
            shop == "greengrocer" -> "Frutería"
            amenity == "marketplace" -> "Plaza de mercado"
            shop == "bakery" -> "Panadería"
            shop == "seafood" -> "Pescadería"
            shop == "dairy" -> "Lácteos"
            shop == "deli" || shop == "frozen_food" -> "Tienda especializada"
            else -> "Tienda de barrio"
        }
    }
}

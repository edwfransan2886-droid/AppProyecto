package com.example.appproyecto

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.transition.TransitionManager
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.shape.CornerFamily
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TiendasCercanas : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var recyclerTiendas: RecyclerView
    private lateinit var layoutLoading: LinearLayout
    private lateinit var layoutEmpty: LinearLayout
    private lateinit var layoutNoInternet: LinearLayout
    private lateinit var layoutError: LinearLayout
    private lateinit var btnSearchThisArea: MaterialButton
    private lateinit var fabLocate: FloatingActionButton
    private lateinit var tvFaltantesSubtitle: TextView
    private lateinit var btnBack: ImageButton

    private lateinit var chipParaTuReceta: Chip
    private lateinit var chipTodas: Chip
    private lateinit var chipSuper: Chip
    private lateinit var chipTienda: Chip
    private lateinit var chipCarniceria: Chip
    private lateinit var chipFruteria: Chip

    // Ruta "Cómo llegar" dentro de la app (panel inferior con 4 modos)
    private enum class ModoRuta(val perfil: String, val factorTiempo: Double, val aproximado: Boolean) {
        PIE("routed-foot", 1.0, false),
        BICI("routed-bike", 1.0, false),
        MOTO("routed-car", 0.85, true),   // OSRM no tiene perfil de moto: ruta de carro, tiempo estimado
        CARRO("routed-car", 1.0, false)
    }

    private lateinit var rootLayout: ConstraintLayout
    private val constraintsOriginales = ConstraintSet()
    private lateinit var panelRuta: MaterialCardView
    private lateinit var tvRutaTiempo: TextView
    private lateinit var tvRutaDetalle: TextView
    private lateinit var tvRutaDestino: TextView
    private lateinit var tvRutaTipo: TextView
    private lateinit var toggleModoRuta: MaterialButtonToggleGroup
    private lateinit var tvAttribution: TextView
    private val botonesModo = mutableMapOf<ModoRuta, MaterialButton>()
    private var rutasPorModo: Map<ModoRuta, Ruta?> = emptyMap()
    private var modoRuta = ModoRuta.PIE
    private var rutaOverlay: Polyline? = null
    private var rutaJob: Job? = null
    private var tiendaRuta: OverpassRepository.StoreItem? = null

    private var myLocationOverlay: MyLocationNewOverlay? = null
    private var userLocation: Location? = null
    private var lastQueriedLocation: Location? = null
    private var searchJob: Job? = null

    private val allStores = mutableListOf<OverpassRepository.StoreItem>()
    private val displayedStores = mutableListOf<OverpassRepository.StoreItem>()
    private lateinit var tiendasAdapter: TiendasAdapter

    private var currentFilter = "Todas"
    private var missingIngredientsList = listOf<String>()

    private var locationStartTime = 0L
    private val locationHandler = Handler(Looper.getMainLooper())
    private var locationTimeoutRunnable: Runnable? = null
    private var freshLocationSignal: CancellationSignal? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            obtainLocationAndSearch()
        } else {
            Toast.makeText(this, "Permiso de ubicación denegado. Centrado en Aguachica, Cesar.", Toast.LENGTH_LONG).show()
            centerOnAguachicaWithNoPermissionState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // CONFIGURE OSMDROID BEFORE setContentView
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = "QueCocino-Android/1.0 (proyecto universitario; contacto: programacion277@gmail.com)"
        Configuration.getInstance().osmdroidBasePath = File(cacheDir, "osmdroid")
        Configuration.getInstance().osmdroidTileCache = File(cacheDir, "osmdroid/tiles_v2")

        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tiendas_cercanas)

        val root = findViewById<View>(R.id.main)
        val headerLayout = findViewById<View>(R.id.header_layout)
        val originalHeaderPaddingTop = headerLayout.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom)
            headerLayout.setPadding(
                headerLayout.paddingLeft,
                originalHeaderPaddingTop + systemBars.top,
                headerLayout.paddingRight,
                headerLayout.paddingBottom
            )
            insets
        }

        missingIngredientsList = intent.getStringArrayListExtra("FALTANTES") ?: emptyList()

        initViews()
        setupMap()
        setupChips()

        checkPermissionsAndLoad()
    }

    private fun initViews() {
        mapView = findViewById(R.id.map_view)
        recyclerTiendas = findViewById(R.id.recycler_tiendas)
        layoutLoading = findViewById(R.id.layout_loading)
        layoutEmpty = findViewById(R.id.layout_empty)
        layoutNoInternet = findViewById(R.id.layout_no_internet)
        layoutError = findViewById(R.id.layout_error)
        btnSearchThisArea = findViewById(R.id.btn_search_this_area)
        fabLocate = findViewById(R.id.fab_locate)
        tvFaltantesSubtitle = findViewById(R.id.tv_faltantes_subtitle)
        btnBack = findViewById(R.id.btn_back)

        chipParaTuReceta = findViewById(R.id.chip_para_tu_receta)
        chipTodas = findViewById(R.id.chip_todas)
        chipSuper = findViewById(R.id.chip_super)
        chipTienda = findViewById(R.id.chip_tienda)
        chipCarniceria = findViewById(R.id.chip_carniceria)
        chipFruteria = findViewById(R.id.chip_fruteria)

        btnBack.setOnClickListener { finish() }

        val btnShoppingList = findViewById<ImageButton>(R.id.btn_shopping_list)
        btnShoppingList?.setOnClickListener {
            startActivity(Intent(this, ListaCompras::class.java))
        }

        if (missingIngredientsList.isNotEmpty()) {
            tvFaltantesSubtitle.text = "Te faltan: " + missingIngredientsList.joinToString(", ")
            tvFaltantesSubtitle.visibility = View.VISIBLE

            chipParaTuReceta.visibility = View.VISIBLE
            chipParaTuReceta.isChecked = true
            chipTodas.isChecked = false
            currentFilter = "Para tu receta"
        } else {
            tvFaltantesSubtitle.visibility = View.GONE
            chipParaTuReceta.visibility = View.GONE
            chipTodas.isChecked = true
            currentFilter = "Todas"
        }

        recyclerTiendas.layoutManager = LinearLayoutManager(this)
        tiendasAdapter = TiendasAdapter(
            displayedStores,
            missingIngredientsList,
            onItemClick = { store -> centerMapOnStore(store) },
            onComoLlegar = { store -> mostrarRuta(store) }
        )
        recyclerTiendas.adapter = tiendasAdapter

        // Panel inferior de ruta
        rootLayout = findViewById(R.id.main)
        constraintsOriginales.clone(rootLayout)
        panelRuta = findViewById(R.id.panel_ruta)
        val radio = 24f * resources.displayMetrics.density
        panelRuta.shapeAppearanceModel = panelRuta.shapeAppearanceModel.toBuilder()
            .setTopLeftCorner(CornerFamily.ROUNDED, radio)
            .setTopRightCorner(CornerFamily.ROUNDED, radio)
            .setBottomLeftCornerSize(0f)
            .setBottomRightCornerSize(0f)
            .build()
        tvRutaTiempo = findViewById(R.id.tv_ruta_tiempo)
        tvRutaDetalle = findViewById(R.id.tv_ruta_detalle)
        tvRutaDestino = findViewById(R.id.tv_ruta_destino)
        tvRutaTipo = findViewById(R.id.tv_ruta_tipo)
        tvAttribution = findViewById(R.id.tv_attribution)
        toggleModoRuta = findViewById(R.id.toggle_modo_ruta)
        botonesModo[ModoRuta.PIE] = findViewById(R.id.btn_modo_pie)
        botonesModo[ModoRuta.BICI] = findViewById(R.id.btn_modo_bici)
        botonesModo[ModoRuta.MOTO] = findViewById(R.id.btn_modo_moto)
        botonesModo[ModoRuta.CARRO] = findViewById(R.id.btn_modo_carro)
        findViewById<ImageButton>(R.id.btn_cerrar_ruta).setOnClickListener { cerrarRuta() }
        toggleModoRuta.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                modoRuta = botonesModo.entries.firstOrNull { it.value.id == checkedId }?.key ?: ModoRuta.PIE
                aplicarModoRuta()
            }
        }

        fabLocate.setOnClickListener {
            userLocation?.let { loc ->
                mapView.controller.animateTo(GeoPoint(loc.latitude, loc.longitude))
                mapView.controller.setZoom(14.0)
            } ?: run {
                Toast.makeText(this, "Ubicación real no disponible", Toast.LENGTH_SHORT).show()
            }
        }

        btnSearchThisArea.setOnClickListener {
            val center = mapView.mapCenter
            val centerLoc = Location("map_center").apply {
                latitude = center.latitude
                longitude = center.longitude
            }
            fetchStoresAround(centerLoc)
            btnSearchThisArea.visibility = View.GONE
        }

        findViewById<MaterialButton>(R.id.btn_retry_net).setOnClickListener {
            checkPermissionsAndLoad()
        }

        findViewById<MaterialButton>(R.id.btn_retry_error).setOnClickListener {
            checkPermissionsAndLoad()
        }
    }

    private fun setupMap() {
        val osmHot = XYTileSource(
            "OSM-HOT", 0, 19, 256, ".png",
            arrayOf(
                "https://a.tile.openstreetmap.fr/hot/",
                "https://b.tile.openstreetmap.fr/hot/",
                "https://c.tile.openstreetmap.fr/hot/"
            ),
            "© OpenStreetMap contributors, tiles HOT / OSM France"
        )
        mapView.setTileSource(osmHot)
        mapView.setMultiTouchControls(true)
        mapView.minZoomLevel = 5.0
        mapView.maxZoomLevel = 19.0

        // Centrar de inmediato en Aguachica para que el mapa nunca aparezca vacío
        val aguachica = GeoPoint(8.3104, -73.6166)
        mapView.controller.setCenter(aguachica)
        mapView.controller.setZoom(14.0)

        mapView.addMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                checkMapMovement()
                return true
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                return true
            }
        })
    }

    private fun setupChips() {
        val chipGroup = mutableListOf<Chip>()
        if (missingIngredientsList.isNotEmpty()) {
            chipGroup.add(chipParaTuReceta)
        }
        chipGroup.addAll(listOf(chipTodas, chipSuper, chipTienda, chipCarniceria, chipFruteria))

        for (chip in chipGroup) {
            chip.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    for (other in chipGroup) {
                        if (other != chip) other.isChecked = false
                    }
                    currentFilter = when (chip.id) {
                        R.id.chip_para_tu_receta -> "Para tu receta"
                        R.id.chip_super -> "Supermercados"
                        R.id.chip_tienda -> "Tiendas de barrio"
                        R.id.chip_carniceria -> "Carnicerías"
                        R.id.chip_fruteria -> "Fruterías y mercado"
                        else -> "Todas"
                    }
                    filterAndDisplayStores()
                }
            }
        }
    }

    private fun checkPermissionsAndLoad() {
        val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            obtainLocationAndSearch()
        } else {
            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    private fun obtainLocationAndSearch() {
        val locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            centerOnAguachicaWithNoPermissionState()
            return
        }

        val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val netEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (!gpsEnabled && !netEnabled) {
            showGpsDisabledDialog()
            return
        }

        locationStartTime = System.currentTimeMillis()
        locationTimeoutRunnable?.let { locationHandler.removeCallbacks(it) }

        // 1. getLastKnownLocation de FUSED, NETWORK y GPS (< 15 min)
        val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        var bestLastLoc: Location? = null
        val now = System.currentTimeMillis()

        val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            for (p in providers) {
                try {
                    val l = locationManager.getLastKnownLocation(p)
                    if (l != null && (now - l.time < 15 * 60 * 1000L)) {
                        if (bestLastLoc == null || l.time > bestLastLoc.time) {
                            bestLastLoc = l
                        }
                    }
                } catch (ignored: Exception) {}
            }
        }

        if (bestLastLoc != null) {
            val locTimeMs = System.currentTimeMillis() - locationStartTime
            Log.d("TiendasPerf", "Obtener ubicación: $locTimeMs ms")
            setUserLocationAndSearch(bestLastLoc)
        } else {
            if (allStores.isEmpty()) showLoading(true)
        }

        // 2. getCurrentLocation fresca en paralelo usando FUSED o NETWORK (NO GPS)
        val freshProvider = if (locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
            LocationManager.FUSED_PROVIDER
        } else {
            LocationManager.NETWORK_PROVIDER
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && (fineGranted || coarseGranted)) {
            try {
                freshLocationSignal = CancellationSignal()
                locationManager.getCurrentLocation(freshProvider, freshLocationSignal, mainExecutor) { freshLoc ->
                    if (freshLoc != null) {
                        val prev = userLocation
                        if (prev == null || freshLoc.distanceTo(prev) > 300f) {
                            val locTimeMs = System.currentTimeMillis() - locationStartTime
                            Log.d("TiendasPerf", "Obtener ubicación: $locTimeMs ms")
                            setUserLocationAndSearch(freshLoc)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("TiendasPerf", "Error en getCurrentLocation: ${e.message}")
            }
        }

        // 3. Fallback a los 5 segundos si no hay ubicación real
        val timeoutRunnable = Runnable {
            freshLocationSignal?.cancel()
            if (userLocation == null) {
                Log.d("TiendasPerf", "Obtener ubicación: 5000 ms")
                Snackbar.make(findViewById(R.id.main), "Usando el centro de Aguachica", Snackbar.LENGTH_SHORT).show()
                val aguachicaLoc = Location("aguachica").apply {
                    latitude = 8.3104
                    longitude = -73.6166
                }
                setUserLocationAndSearch(aguachicaLoc)
            }
        }
        locationTimeoutRunnable = timeoutRunnable
        locationHandler.postDelayed(timeoutRunnable, 5000L)
    }

    private fun setUserLocationAndSearch(loc: Location) {
        userLocation = loc
        val geoPoint = GeoPoint(loc.latitude, loc.longitude)
        mapView.controller.setCenter(geoPoint)
        mapView.controller.setZoom(14.0)

        if (myLocationOverlay == null) {
            myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), mapView).apply {
                enableMyLocation()
                enableFollowLocation()
            }
            mapView.overlays.add(myLocationOverlay)
        }

        fetchStoresAround(loc)
    }

    private fun centerOnAguachicaWithNoPermissionState() {
        showLoading(false)
        userLocation = null
        val aguachica = GeoPoint(8.3104, -73.6166)
        mapView.controller.setCenter(aguachica)
        mapView.controller.setZoom(14.0)
        showEmptyState("Permiso de ubicación requerido para buscar tiendas cercanas. Centrado en Aguachica, Cesar.")
    }

    private fun showGpsDisabledDialog() {
        AlertDialog.Builder(this)
            .setTitle("Ubicación desactivada")
            .setMessage("Activa la ubicación para ver tiendas cercanas.")
            .setPositiveButton("Activar") { _, _ ->
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton("Cancelar") { _, _ ->
                centerOnAguachicaWithNoPermissionState()
            }
            .show()
    }

    private fun fetchStoresAround(loc: Location) {
        if (!NetworkUtils.isInternetAvailable(this)) {
            if (allStores.isEmpty()) {
                showNoInternetState()
            } else {
                Snackbar.make(findViewById(R.id.main), "Sin conexión a Internet. Mostrando tiendas cargadas.", Snackbar.LENGTH_SHORT).show()
            }
            return
        }

        if (allStores.isEmpty()) {
            showLoading(true)
        }

        lastQueriedLocation = loc

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            val userAgent = Configuration.getInstance().userAgentValue
            var intento = 0
            // Reintenta automáticamente hasta obtener respuesta (sin mostrar mensaje de error).
            // Se detiene solo al salir de la pantalla o al hacer una nueva búsqueda.
            while (isActive) {
                try {
                    val stores = OverpassRepository.fetchStores(
                        applicationContext,
                        loc.latitude,
                        loc.longitude,
                        userAgent,
                        onLocalLoaded = { localStores ->
                            lifecycleScope.launch(Dispatchers.Main) {
                                updateStoreListAndUI(localStores, loc)
                            }
                        }
                    )
                    updateStoreListAndUI(stores, loc)
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    intento++
                    // Espera creciente entre intentos: 2 s, 4 s, 8 s y luego 15 s
                    val espera = minOf(2000L shl (intento - 1).coerceAtMost(3), 15000L)
                    Log.w("TiendasPerf", "Intento $intento falló (${e.message}). Reintentando en $espera ms")
                    if (allStores.isEmpty()) {
                        showLoading(true)   // sigue mostrando "Buscando tiendas cerca de ti..."
                    } else {
                        hideAllStates()     // conserva las tiendas que ya se ven
                    }
                    delay(espera)
                }
            }
        }
    }

    private fun updateStoreListAndUI(stores: List<OverpassRepository.StoreItem>, loc: Location) {
        allStores.clear()
        for (store in stores) {
            val storeLoc = Location("store").apply {
                latitude = store.lat
                longitude = store.lon
            }
            store.distanceMeters = loc.distanceTo(storeLoc)
        }
        allStores.addAll(stores)
        allStores.sortBy { it.distanceMeters }

        showLoading(false)
        filterAndDisplayStores()
    }

    private fun checkMapMovement() {
        // Mientras se muestra una ruta no se ofrece "Buscar en esta zona"
        if (::panelRuta.isInitialized && panelRuta.visibility == View.VISIBLE) return
        val last = lastQueriedLocation ?: return
        val center = mapView.mapCenter
        val centerLoc = Location("center").apply {
            latitude = center.latitude
            longitude = center.longitude
        }
        val distance = last.distanceTo(centerLoc)
        if (distance > 1000f) { // > 1 km
            btnSearchThisArea.visibility = View.VISIBLE
        } else {
            btnSearchThisArea.visibility = View.GONE
        }
    }

    private fun filterAndDisplayStores() {
        displayedStores.clear()
        var filtered = when (currentFilter) {
            "Para tu receta" -> {
                allStores.filter { store ->
                    missingIngredientsList.any { ing -> store.type in getShopTypesForIngredient(ing) }
                }
            }
            "Supermercados" -> allStores.filter { it.type == "Supermercado" }
            "Tiendas de barrio" -> allStores.filter { it.type == "Tienda de barrio" }
            "Carnicerías" -> allStores.filter { it.type == "Carnicería" }
            "Fruterías y mercado" -> allStores.filter { it.type == "Frutería" || it.type == "Plaza de mercado" }
            else -> allStores
        }

        if (currentFilter == "Para tu receta" && filtered.isEmpty() && allStores.isNotEmpty()) {
            currentFilter = "Todas"
            chipParaTuReceta.isChecked = false
            chipTodas.isChecked = true
            Snackbar.make(findViewById(R.id.main), "Mostrando todas las tiendas cercanas", Snackbar.LENGTH_SHORT).show()
            filtered = allStores
        }

        Log.d("TiendasPerf", "Tiendas después de filtro de chip ('$currentFilter'): ${filtered.size}")

        displayedStores.addAll(filtered.sortedBy { it.distanceMeters })
        tiendasAdapter.notifyDataSetChanged()

        updateMapMarkers()

        if (displayedStores.isEmpty()) {
            showEmptyState("No encontramos tiendas en esta zona. Prueba moviendo el mapa y pulsando Buscar en esta zona")
        } else {
            hideAllStates()
        }
    }

    private fun updateMapMarkers() {
        val overlaysToRemove = mapView.overlays.filter { it is Marker }
        mapView.overlays.removeAll(overlaysToRemove)

        for (store in displayedStores) {
            val marker = Marker(mapView)
            marker.position = GeoPoint(store.lat, store.lon)
            marker.title = store.name
            marker.snippet = "${store.type} • ${formatDistance(store.distanceMeters)}"
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            mapView.overlays.add(marker)
        }
        mapView.invalidate()
    }

    private fun formatDistance(meters: Float): String {
        return if (meters >= 1000f) {
            String.format(Locale.US, "%.1f km", meters / 1000f)
        } else {
            String.format(Locale.US, "%d m", meters.toInt())
        }
    }

    private fun centerMapOnStore(store: OverpassRepository.StoreItem) {
        val point = GeoPoint(store.lat, store.lon)
        mapView.controller.animateTo(point)
        mapView.controller.setZoom(17.0)

        for (overlay in mapView.overlays) {
            if (overlay is Marker && overlay.position.latitude == store.lat && overlay.position.longitude == store.lon) {
                overlay.showInfoWindow()
                break
            }
        }
    }

    private fun showLoading(show: Boolean) {
        layoutLoading.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            layoutEmpty.visibility = View.GONE
            layoutNoInternet.visibility = View.GONE
            layoutError.visibility = View.GONE
        }
    }

    private fun showEmptyState(msg: String) {
        layoutLoading.visibility = View.GONE
        layoutEmpty.visibility = View.VISIBLE
        layoutNoInternet.visibility = View.GONE
        layoutError.visibility = View.GONE
        val tv = layoutEmpty.findViewById<TextView>(android.R.id.text1) ?: layoutEmpty.getChildAt(1) as? TextView
        tv?.text = msg
    }

    private fun showNoInternetState() {
        layoutLoading.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        layoutNoInternet.visibility = View.VISIBLE
        layoutError.visibility = View.GONE
    }

    private fun showErrorState() {
        layoutLoading.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        layoutNoInternet.visibility = View.GONE
        layoutError.visibility = View.VISIBLE
    }

    private fun hideAllStates() {
        layoutLoading.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        layoutNoInternet.visibility = View.GONE
        layoutError.visibility = View.GONE
    }

    // ---------- "Cómo llegar" dentro de la app (ruta OSRM sobre OpenStreetMap) ----------

    private data class Ruta(val puntos: List<GeoPoint>, val metros: Double, val segundos: Double)

    private fun nombreModo(modo: ModoRuta): String = getString(
        when (modo) {
            ModoRuta.PIE -> R.string.ruta_a_pie
            ModoRuta.BICI -> R.string.ruta_bici
            ModoRuta.MOTO -> R.string.ruta_moto
            ModoRuta.CARRO -> R.string.ruta_carro
        }
    )

    private fun mostrarRuta(store: OverpassRepository.StoreItem) {
        val origen = userLocation
        if (origen == null) {
            Snackbar.make(findViewById(R.id.main), getString(R.string.ruta_sin_ubicacion), Snackbar.LENGTH_LONG).show()
            return
        }

        tiendaRuta = store
        rutasPorModo = emptyMap()

        // Destino
        tvRutaDestino.text = store.name
        val encontrables = missingIngredientsList.filter { ing -> store.type in getShopTypesForIngredient(ing) }
        tvRutaTipo.text = if (encontrables.isNotEmpty()) {
            getString(R.string.ruta_puedes_encontrar, store.type, encontrables.joinToString(", "))
        } else store.type

        // Estado "calculando"
        tvRutaTiempo.text = getString(R.string.ruta_calculando)
        tvRutaDetalle.text = ""
        for ((modo, boton) in botonesModo) {
            boton.text = "${nombreModo(modo)}\n…"
            boton.contentDescription = nombreModo(modo)
        }
        mostrarPanelRuta(true)

        rutaJob?.cancel()
        rutaJob = lifecycleScope.launch {
            // Se piden en paralelo a pie, bici y carro (la moto usa la ruta del carro)
            val perfiles = ModoRuta.values().map { it.perfil }.distinct()
            val resultados = perfiles.map { perfil ->
                async(Dispatchers.IO) {
                    perfil to pedirRuta(origen.latitude, origen.longitude, store.lat, store.lon, perfil)
                }
            }.awaitAll().toMap()
            if (tiendaRuta != store) return@launch

            rutasPorModo = ModoRuta.values().associateWith { modo ->
                resultados[modo.perfil]?.let { it.copy(segundos = it.segundos * modo.factorTiempo) }
            }

            for ((modo, boton) in botonesModo) {
                val ruta = rutasPorModo[modo]
                val tiempo = if (ruta != null) {
                    (if (modo.aproximado) "≈" else "") + formatDuracion(ruta.segundos)
                } else getString(R.string.ruta_sin_ruta)
                boton.text = "${nombreModo(modo)}\n$tiempo"
                boton.contentDescription = "${nombreModo(modo)}, $tiempo"
            }
            aplicarModoRuta()
        }
    }

    /** Muestra en el mapa y en el panel la ruta del modo seleccionado. */
    private fun aplicarModoRuta() {
        if (tiendaRuta == null || rutasPorModo.isEmpty()) return
        val ruta = rutasPorModo[modoRuta]
        if (ruta == null || ruta.puntos.size < 2) {
            rutaOverlay?.let { mapView.overlays.remove(it) }
            rutaOverlay = null
            mapView.invalidate()
            tvRutaTiempo.text = getString(R.string.ruta_sin_ruta)
            tvRutaDetalle.text = getString(R.string.ruta_error)
            return
        }
        dibujarRuta(ruta.puntos)
        tvRutaTiempo.text = (if (modoRuta.aproximado) "≈ " else "") + formatDuracion(ruta.segundos)
        val llegada = SimpleDateFormat("h:mm a", Locale("es", "CO"))
            .format(Date(System.currentTimeMillis() + (ruta.segundos * 1000).toLong()))
        tvRutaDetalle.text = getString(R.string.ruta_detalle, formatDistance(ruta.metros.toFloat()), llegada)
    }

    /** Abre/cierra el panel inferior; mientras está abierto el mapa crece hasta el borde del panel. */
    private fun mostrarPanelRuta(mostrar: Boolean) {
        TransitionManager.beginDelayedTransition(rootLayout)
        if (mostrar) {
            val set = ConstraintSet()
            set.clone(constraintsOriginales)
            set.constrainHeight(R.id.map_container, ConstraintSet.MATCH_CONSTRAINT)
            set.constrainDefaultHeight(R.id.map_container, ConstraintSet.MATCH_CONSTRAINT_SPREAD)
            set.connect(R.id.map_container, ConstraintSet.BOTTOM, R.id.panel_ruta, ConstraintSet.TOP)
            set.setVisibility(R.id.panel_ruta, View.VISIBLE)
            set.applyTo(rootLayout)
            tvAttribution.visibility = View.GONE   // el crédito de OSM se muestra dentro del panel
            btnSearchThisArea.visibility = View.GONE
        } else {
            constraintsOriginales.applyTo(rootLayout)
            panelRuta.visibility = View.GONE
            tvAttribution.visibility = View.VISIBLE
        }
    }

    /** Pide la ruta por calles al servicio OSRM de OpenStreetMap (FOSSGIS). Devuelve null si falla. */
    private fun pedirRuta(latOrigen: Double, lonOrigen: Double, latDestino: Double, lonDestino: Double, perfil: String): Ruta? {
        val url = "https://routing.openstreetmap.de/$perfil/route/v1/driving/" +
                "$lonOrigen,$latOrigen;$lonDestino,$latDestino?overview=full&geometries=geojson"
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", Configuration.getInstance().userAgentValue)
                .build()
            OkHttpProvider.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                if (json.optString("code") != "Ok") return null
                val route = json.getJSONArray("routes").getJSONObject(0)
                val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
                val puntos = ArrayList<GeoPoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val c = coords.getJSONArray(i)
                    puntos.add(GeoPoint(c.getDouble(1), c.getDouble(0)))
                }
                Ruta(puntos, route.getDouble("distance"), route.getDouble("duration"))
            }
        } catch (e: Exception) {
            Log.e("TiendasRuta", "Error calculando ruta ($perfil): ${e.message}")
            null
        }
    }

    private fun dibujarRuta(puntos: List<GeoPoint>) {
        rutaOverlay?.let { mapView.overlays.remove(it) }
        val density = resources.displayMetrics.density
        val linea = Polyline(mapView).apply {
            setPoints(puntos)
            outlinePaint.color = ContextCompat.getColor(this@TiendasCercanas, R.color.primary_green)
            outlinePaint.strokeWidth = 6f * density
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.isAntiAlias = true
        }
        // Debajo de los marcadores y de la ubicación del usuario
        mapView.overlays.add(0, linea)
        rutaOverlay = linea
        mapView.invalidate()

        // Ajusta el zoom cuando termine la animación del panel (el mapa cambia de tamaño)
        val caja = BoundingBox.fromGeoPoints(puntos)
        mapView.postDelayed({
            mapView.zoomToBoundingBox(caja.increaseByScale(1.3f), true, (48 * density).toInt())
        }, 350)
    }

    private fun cerrarRuta() {
        rutaJob?.cancel()
        tiendaRuta = null
        rutasPorModo = emptyMap()
        rutaOverlay?.let { mapView.overlays.remove(it) }
        rutaOverlay = null
        mostrarPanelRuta(false)
        mapView.invalidate()
    }

    private fun formatDuracion(segundos: Double): String {
        val minutos = Math.round(segundos / 60.0).toInt().coerceAtLeast(1)
        return if (minutos >= 60) "${minutos / 60} h ${minutos % 60} min" else "$minutos min"
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        locationTimeoutRunnable?.let { locationHandler.removeCallbacks(it) }
        searchJob?.cancel()
        rutaJob?.cancel()
    }

    companion object {
        fun getShopTypesForIngredient(ingredientName: String): Set<String> {
            val norm = Normalizer.normalize(ingredientName.lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            return when {
                norm.contains("leche") || norm.contains("mantequilla") || norm.contains("queso") ||
                norm.contains("crema") || norm.contains("yogur") || norm.contains("yobut") ||
                norm.contains("huevo") -> setOf("Supermercado", "Tienda de barrio", "Lácteos")

                norm.contains("pollo") || norm.contains("carne") || norm.contains("res") ||
                norm.contains("cerdo") || norm.contains("pescado") || norm.contains("chorizo") ||
                norm.contains("filete") || norm.contains("ternera") -> setOf("Carnicería", "Pescadería", "Supermercado")

                norm.contains("tomate") || norm.contains("cebolla") || norm.contains("limon") ||
                norm.contains("papa") || norm.contains("platano") || norm.contains("aguacate") ||
                norm.contains("pimiento") || norm.contains("ajo") || norm.contains("zanahoria") ||
                norm.contains("lechuga") || norm.contains("perejil") || norm.contains("verdura") ||
                norm.contains("fruta") -> setOf("Frutería", "Plaza de mercado", "Supermercado", "Tienda de barrio")

                norm.contains("pan") || norm.contains("harina") || norm.contains("hojaldre") -> setOf("Panadería", "Supermercado")

                else -> setOf("Supermercado", "Tienda de barrio", "Plaza de mercado")
            }
        }
    }

    // RecyclerView Adapter
    class TiendasAdapter(
        private val stores: List<OverpassRepository.StoreItem>,
        private val missingIngredientsList: List<String>,
        private val onItemClick: (OverpassRepository.StoreItem) -> Unit,
        private val onComoLlegar: (OverpassRepository.StoreItem) -> Unit
    ) : RecyclerView.Adapter<TiendasAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tv_store_name)
            val tvTypeDistance: TextView = view.findViewById(R.id.tv_store_type_distance)
            val tvAddress: TextView = view.findViewById(R.id.tv_store_address)
            val tvPuedesEncontrar: TextView = view.findViewById(R.id.tv_puedes_encontrar)
            val btnComoLlegar: MaterialButton = view.findViewById(R.id.btn_como_llegar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_tienda, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val store = stores[position]
            holder.tvName.text = store.name
            val distStr = if (store.distanceMeters >= 1000f) {
                String.format(Locale.US, "%.1f km", store.distanceMeters / 1000f)
            } else {
                String.format(Locale.US, "%d m", store.distanceMeters.toInt())
            }
            holder.tvTypeDistance.text = "${store.type} • $distStr"

            if (!store.address.isNullOrBlank()) {
                holder.tvAddress.text = store.address
                holder.tvAddress.visibility = View.VISIBLE
            } else {
                holder.tvAddress.visibility = View.GONE
            }

            if (missingIngredientsList.isNotEmpty()) {
                val findable = missingIngredientsList.filter { ing -> store.type in getShopTypesForIngredient(ing) }
                if (findable.isNotEmpty()) {
                    holder.tvPuedesEncontrar.text = "Puedes encontrar: ${findable.joinToString(", ")}"
                    holder.tvPuedesEncontrar.visibility = View.VISIBLE
                } else {
                    holder.tvPuedesEncontrar.visibility = View.GONE
                }
            } else {
                holder.tvPuedesEncontrar.visibility = View.GONE
            }

            holder.itemView.setOnClickListener {
                onItemClick(store)
            }

            // "Cómo llegar": muestra la ruta dentro de la app (sin abrir Google Maps)
            holder.btnComoLlegar.setOnClickListener {
                onComoLlegar(store)
            }
        }

        override fun getItemCount() = stores.size
    }
}

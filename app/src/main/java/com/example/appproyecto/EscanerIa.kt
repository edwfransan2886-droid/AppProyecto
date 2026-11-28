package com.example.appproyecto

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Log
import android.util.Size
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.launch

class EscanerIa : AppCompatActivity() {

    companion object {
        private const val CAMERA_PERMISSION_REQUEST_CODE = 100
    }

    class DetectedFoodItem(
        @JvmField val name: String,
        @JvmField val confidence: Int,
        @JvmField val yMin: Float,
        @JvmField val xMin: Float,
        @JvmField val yMax: Float,
        @JvmField val xMax: Float,
        @JvmField val color: Int,
        @JvmField val categoria: String? = null
    )

    private val viewModel: EscanerIaViewModel by viewModels()

    private lateinit var previewView: PreviewView
    private lateinit var ivCapturedImage: ImageView
    private lateinit var boundingBoxView: BoundingBoxView
    private lateinit var btnCapture: ImageButton
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var bottomPanel: View
    private lateinit var tvErrorMessage: TextView
    private lateinit var tvDetectedTitle: TextView
    private lateinit var tvLoadingText: TextView
    private lateinit var containerDetectedItems: LinearLayout
    private lateinit var btnRetry: MaterialButton
    private lateinit var btnAddToFridge: MaterialButton

    private var imageCapture: ImageCapture? = null
    private var detectedItemsList: List<DetectedFoodItem> = emptyList()
    private var lastCapturedBytes: ByteArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_escaner_ia)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initViews()
        observeViewModel()
        checkCameraPermissionAndStart()
    }

    private fun initViews() {
        previewView = findViewById(R.id.preview_view)
        ivCapturedImage = findViewById(R.id.iv_captured_image)
        boundingBoxView = findViewById(R.id.bounding_box_view)
        btnCapture = findViewById(R.id.btn_capture)
        layoutLoading = findViewById(R.id.layout_loading)
        layoutError = findViewById(R.id.layout_error)
        bottomPanel = findViewById(R.id.bottom_panel)
        tvErrorMessage = findViewById(R.id.tv_error_message)
        tvDetectedTitle = findViewById(R.id.tv_detected_title)
        tvLoadingText = findViewById(R.id.tv_loading_text)
        containerDetectedItems = findViewById(R.id.container_detected_items)
        btnRetry = findViewById(R.id.btn_retry)
        btnAddToFridge = findViewById(R.id.btn_add_to_fridge)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        btnCapture.setOnClickListener { capturePhoto() }
        btnRetry.setOnClickListener {
            val bytes = lastCapturedBytes
            if (bytes != null) {
                viewModel.analizarImagen(bytes, this, forzarReintento = true)
            } else {
                resetToLiveCamera()
            }
        }
        findViewById<View>(R.id.btn_new_photo)?.setOnClickListener { resetToLiveCamera() }
        btnAddToFridge.setOnClickListener { saveDetectedFoodsToFridge() }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        is ScannerUiState.Idle -> {
                            layoutLoading.visibility = View.GONE
                            layoutError.visibility = View.GONE
                            btnRetry.isEnabled = true
                        }
                        is ScannerUiState.Loading -> {
                            layoutLoading.visibility = View.VISIBLE
                            layoutError.visibility = View.GONE
                            tvLoadingText.text = state.message
                            btnRetry.isEnabled = false
                        }
                        is ScannerUiState.Success -> {
                            layoutLoading.visibility = View.GONE
                            layoutError.visibility = View.GONE
                            btnRetry.isEnabled = true
                            displayDetectedResults(state.items)
                        }
                        is ScannerUiState.Error -> {
                            layoutLoading.visibility = View.GONE
                            layoutError.visibility = View.VISIBLE
                            tvErrorMessage.text = state.result.mensaje
                            btnRetry.isEnabled = true
                            btnCapture.isEnabled = true
                        }
                    }
                }
            }
        }
    }

    private fun checkCameraPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCameraX()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST_CODE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCameraX()
            } else {
                Toast.makeText(this, "Permiso de cámara requerido", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun startCameraX() {
        // Mientras el usuario apunta, se deja lista la conexión con Gemini
        OkHttpProvider.precalentarConexion()
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                // ~1600x1200 en vez de la foto completa (12 MP): captura y proceso mucho más rápidos.
                // La IA recibe 1024 px igual que antes, así que no se pierde precisión.
                val selectorResolucion = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1600, 1200),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(selectorResolucion)
                    .build()
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture)

            } catch (e: Exception) {
                Toast.makeText(this, "Error al iniciar la cámara", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun capturePhoto() {
        val capture = imageCapture ?: return

        btnCapture.isEnabled = false

        capture.takePicture(ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(imageProxy: ImageProxy) {
                val buffer = imageProxy.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                imageProxy.close()

                lastCapturedBytes = bytes

                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) {
                    ivCapturedImage.setImageBitmap(bitmap)
                    ivCapturedImage.visibility = View.VISIBLE
                    previewView.visibility = View.GONE
                    btnCapture.visibility = View.GONE

                    viewModel.analizarImagen(bytes, this@EscanerIa)
                } else {
                    btnCapture.isEnabled = true
                    Toast.makeText(this@EscanerIa, "No se pudo procesar la foto capturada", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                btnCapture.isEnabled = true
                Log.e("EscanerIA_Debug", "Error al capturar imagen con CameraX: ${exception.message}", exception)
                Toast.makeText(this@EscanerIa, "No se pudo capturar la foto. Intenta de nuevo.", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun displayDetectedResults(items: List<DetectedFoodItem>) {
        detectedItemsList = items
        tvDetectedTitle.text = "Alimentos detectados (${items.size})"

        val boxes = items.map { item ->
            BoundingBoxView.DetectedBox(item.name, item.confidence, item.yMin, item.xMin, item.yMax, item.xMax, item.color)
        }
        boundingBoxView.setBoxes(boxes)

        containerDetectedItems.removeAllViews()

        val grupos = items.groupBy { NeveraUtils.normalizarClave(it.name) }

        for ((_, list) in grupos) {
            if (list.isEmpty()) continue
            val count = list.size
            val firstName = NeveraUtils.capitalizar(list.first().name)
            val maxConfidence = list.maxOf { it.confidence }
            val color = list.first().color

            val displayName = if (count > 1) "$firstName ×$count" else firstName

            val itemView = layoutInflater.inflate(R.layout.item_detected_food, containerDetectedItems, false)
            val dot = itemView.findViewById<View>(R.id.dot_color)
            val tvName = itemView.findViewById<TextView>(R.id.tv_item_name)
            val tvCertainty = itemView.findViewById<TextView>(R.id.tv_item_certainty)
            val ivFoodIcon = itemView.findViewById<ImageView>(R.id.iv_food_icon)

            dot?.setBackgroundColor(color)
            tvName?.text = displayName
            tvCertainty?.text = "$maxConfidence% certeza"
            ivFoodIcon?.setImageResource(IconosAlimentos.iconoPara(this, list.first().name))

            containerDetectedItems.addView(itemView)
        }

        bottomPanel.visibility = View.VISIBLE
    }

    private fun resetToLiveCamera() {
        lastCapturedBytes = null
        viewModel.resetState()
        layoutError.visibility = View.GONE
        layoutLoading.visibility = View.GONE
        bottomPanel.visibility = View.GONE
        ivCapturedImage.visibility = View.GONE
        previewView.visibility = View.VISIBLE
        btnCapture.visibility = View.VISIBLE
        btnCapture.isEnabled = true
        boundingBoxView.setBoxes(null)
        startCameraX()
    }

    private fun saveDetectedFoodsToFridge() {
        if (detectedItemsList.isEmpty()) {
            Toast.makeText(this, "No hay alimentos para agregar", Toast.LENGTH_SHORT).show()
            return
        }

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, "Usuario no autenticado", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = user.uid
        val neveraRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera")

        btnAddToFridge.isEnabled = false

        val nuevos = detectedItemsList.map { item ->
            val catFinal = NeveraUtils.categoriaValidaOClasificar(item.categoria, item.name)
            NeveraUtils.NuevoIngrediente(item.name, 1.0, "uds", catFinal)
        }

        NeveraUtils.agregarIngredientes(neveraRef, nuevos, object : NeveraUtils.Callback {
            override fun onSuccess(creados: Int, actualizados: Int) {
                val msg = if (creados > 0 && actualizados > 0) {
                    "$creados nuevos y $actualizados actualizados en tu nevera"
                } else if (actualizados > 0) {
                    "Cantidades actualizadas en tu nevera"
                } else {
                    "Alimentos agregados a tu nevera"
                }
                Toast.makeText(this@EscanerIa, msg, Toast.LENGTH_SHORT).show()
                startActivity(Intent(this@EscanerIa, Nevera::class.java))
                finish()
            }

            override fun onError(e: Exception) {
                btnAddToFridge.isEnabled = true
                Toast.makeText(this@EscanerIa, "Error al guardar en la nevera", Toast.LENGTH_SHORT).show()
            }
        })
    }
}

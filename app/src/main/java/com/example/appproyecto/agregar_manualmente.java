package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class agregar_manualmente extends AppCompatActivity {

    private LinearLayout tabBuscarLista, tabEscribirManualmente;
    private View layoutBuscarListaContent, layoutEscribirManualmenteContent;
    private ImageView ivTabSearchIcon, ivTabManualIcon;
    private TextView tvTabSearchText, tvTabManualText;
    private NestedScrollView scrollViewBuscarLista;

    private View bottomPanel;
    private View spacerBottom;
    private ImageView ivPanelIcon;
    private TextView tvPanelName, tvPanelQuantity;
    private TextView chipUds, chipG, chipMl, chipKg, chipL;

    private EditText etManualName, etManualQuantity;
    private TextView chipCatVerduras, chipCatFrutas, chipCatLacteos, chipCatCarnes;
    private TextView chipManualUds, chipManualG, chipManualMl, chipManualKg, chipManualL;
    private MaterialButton btnSaveManual;

    private String selectedManualCategory = "Sin categoría";
    private String selectedManualUnit = "uds";
    private View iconoManualSeleccionado;
    private String nombreIconoSeleccionado;

    private int selectedCardId = -1;
    private final Map<Integer, ProductState> productStates = new HashMap<>();
    private ProductState currentProduct = null;

    static class ProductState {
        String name;
        int iconResId;
        String quantity = "1";
        String unit = "uds";

        ProductState(String name, int iconResId) {
            this.name = name;
            this.iconResId = iconResId;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_agregar_manualmente);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        tabBuscarLista = findViewById(R.id.tab_buscar_lista);
        tabEscribirManualmente = findViewById(R.id.tab_escribir_manualmente);
        layoutBuscarListaContent = findViewById(R.id.layout_buscar_lista_content);
        layoutEscribirManualmenteContent = findViewById(R.id.layout_escribir_manualmente_content);
        scrollViewBuscarLista = (NestedScrollView) layoutBuscarListaContent;

        ivTabSearchIcon = findViewById(R.id.iv_tab_search_icon);
        ivTabManualIcon = findViewById(R.id.iv_tab_manual_icon);
        tvTabSearchText = findViewById(R.id.tv_tab_search_text);
        tvTabManualText = findViewById(R.id.tv_tab_manual_text);

        bottomPanel = findViewById(R.id.bottom_panel);
        spacerBottom = findViewById(R.id.spacer_bottom);
        ivPanelIcon = findViewById(R.id.iv_panel_icon);
        tvPanelName = findViewById(R.id.tv_panel_name);
        tvPanelQuantity = findViewById(R.id.tv_panel_quantity);

        chipUds = findViewById(R.id.chip_uds);
        chipG = findViewById(R.id.chip_g);
        chipMl = findViewById(R.id.chip_ml);
        chipKg = findViewById(R.id.chip_kg);
        chipL = findViewById(R.id.chip_L);

        initManualFormViews();

        tabBuscarLista.setOnClickListener(v -> showBuscarListaView());
        tabEscribirManualmente.setOnClickListener(v -> showEscribirManualmenteView());

        initProductStates();
        setupProductCards();
        setupUnitChips();
        setupKeypad();
    }

    private void hideKeyboard(View view) {
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
            view.clearFocus();
        }
    }

    private void initManualFormViews() {
        etManualName = findViewById(R.id.et_manual_name);
        etManualQuantity = findViewById(R.id.et_manual_quantity);

        chipCatVerduras = findViewById(R.id.chip_cat_verduras);
        chipCatFrutas = findViewById(R.id.chip_cat_frutas);
        chipCatLacteos = findViewById(R.id.chip_cat_lacteos);
        chipCatCarnes = findViewById(R.id.chip_cat_carnes);

        chipManualUds = findViewById(R.id.chip_manual_uds);
        chipManualG = findViewById(R.id.chip_manual_g);
        chipManualMl = findViewById(R.id.chip_manual_ml);
        chipManualKg = findViewById(R.id.chip_manual_kg);
        chipManualL = findViewById(R.id.chip_manual_L);

        btnSaveManual = findViewById(R.id.btn_save_manual);
        initIconGrid();

        if (etManualName != null) {
            etManualName.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideKeyboard(v);
                    return true;
                }
                return false;
            });
        }

        if (etManualQuantity != null) {
            etManualQuantity.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideKeyboard(v);
                    return true;
                }
                return false;
            });
        }

        View mainRoot = findViewById(R.id.main);
        if (mainRoot != null) mainRoot.setOnClickListener(v -> hideKeyboard(v));
        if (layoutEscribirManualmenteContent != null) {
            layoutEscribirManualmenteContent.setOnClickListener(v -> hideKeyboard(v));
        }
        if (layoutBuscarListaContent != null) {
            layoutBuscarListaContent.setOnClickListener(v -> hideKeyboard(v));
        }

        if (chipCatVerduras != null) chipCatVerduras.setOnClickListener(v -> selectManualCategory("Verduras", chipCatVerduras));
        if (chipCatFrutas != null) chipCatFrutas.setOnClickListener(v -> selectManualCategory("Frutas", chipCatFrutas));
        if (chipCatLacteos != null) chipCatLacteos.setOnClickListener(v -> selectManualCategory("Lácteos", chipCatLacteos));
        if (chipCatCarnes != null) chipCatCarnes.setOnClickListener(v -> selectManualCategory("Carnes", chipCatCarnes));

        if (chipManualUds != null) chipManualUds.setOnClickListener(v -> selectManualUnit("uds", chipManualUds));
        if (chipManualG != null) chipManualG.setOnClickListener(v -> selectManualUnit("g", chipManualG));
        if (chipManualMl != null) chipManualMl.setOnClickListener(v -> selectManualUnit("ml", chipManualMl));
        if (chipManualKg != null) chipManualKg.setOnClickListener(v -> selectManualUnit("kg", chipManualKg));
        if (chipManualL != null) chipManualL.setOnClickListener(v -> selectManualUnit("L", chipManualL));

        if (btnSaveManual != null) {
            btnSaveManual.setOnClickListener(v -> guardarProductoManual());
        }
    }

    /** Cuadrícula "Elige un icono": al tocar uno se marca y escribe su nombre en el campo. */
    private void initIconGrid() {
        GridLayout grid = findViewById(R.id.grid_iconos_manual);
        if (grid == null) return;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View icono = grid.getChildAt(i);
            if (icono.getTag() instanceof String) {
                icono.setOnClickListener(v -> seleccionarIconoManual(v));
            }
        }
        if (etManualName != null) {
            etManualName.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override
                public void afterTextChanged(Editable s) {
                    // Si el usuario escribe otro nombre, se quita la marca del icono
                    if (iconoManualSeleccionado != null && nombreIconoSeleccionado != null
                            && !nombreIconoSeleccionado.equalsIgnoreCase(s.toString().trim())) {
                        iconoManualSeleccionado.setBackgroundResource(R.drawable.ingredient_item_background);
                        iconoManualSeleccionado = null;
                        nombreIconoSeleccionado = null;
                    }
                }
            });
        }
    }

    private void seleccionarIconoManual(View icono) {
        if (iconoManualSeleccionado != null) {
            iconoManualSeleccionado.setBackgroundResource(R.drawable.ingredient_item_background);
        }
        icono.setBackgroundResource(R.drawable.filter_chip_active);
        String nombre = (String) icono.getTag();
        nombreIconoSeleccionado = nombre;
        iconoManualSeleccionado = icono;
        if (etManualName != null) {
            etManualName.setText(nombre);
            etManualName.setSelection(nombre.length());
        }
    }

    private void selectManualCategory(String category, TextView selectedChip) {
        if (selectedManualCategory.equals(category)) {
            selectedManualCategory = "Sin categoría";
            selectedChip.setBackgroundResource(R.drawable.ingredient_item_background);
            selectedChip.setTextColor(ContextCompat.getColor(this, R.color.dark_grey));
        } else {
            selectedManualCategory = category;
            TextView[] categoryChips = {chipCatVerduras, chipCatFrutas, chipCatLacteos, chipCatCarnes};
            for (TextView chip : categoryChips) {
                if (chip != null) {
                    chip.setBackgroundResource(R.drawable.ingredient_item_background);
                    chip.setTextColor(ContextCompat.getColor(this, R.color.dark_grey));
                }
            }
            selectedChip.setBackgroundResource(R.drawable.filter_chip_active);
            selectedChip.setTextColor(ContextCompat.getColor(this, R.color.primary_green));
        }
    }

    private void selectManualUnit(String unit, TextView selectedChip) {
        selectedManualUnit = unit;
        TextView[] unitChips = {chipManualUds, chipManualG, chipManualMl, chipManualKg, chipManualL};
        for (TextView chip : unitChips) {
            if (chip != null) {
                chip.setBackgroundResource(R.drawable.chip_unit_inactive);
                chip.setTextColor(ContextCompat.getColor(this, R.color.text_grey));
            }
        }
        selectedChip.setBackgroundResource(R.drawable.chip_unit_active);
        selectedChip.setTextColor(ContextCompat.getColor(this, R.color.white));
    }

    private void initProductStates() {
        productStates.put(R.id.card_tomate, new ProductState("Tomate", R.drawable.tomate));
        productStates.put(R.id.card_lechuga, new ProductState("Lechuga", R.drawable.lechuga));
        productStates.put(R.id.card_cebolla, new ProductState("Cebolla", R.drawable.cebolla));
        productStates.put(R.id.card_zanahoria, new ProductState("Zanahoria", R.drawable.zanahorias));
        productStates.put(R.id.card_ajo, new ProductState("Ajo", R.drawable.ajo));
        productStates.put(R.id.card_limon, new ProductState("Limón", R.drawable.limon));
        productStates.put(R.id.card_naranja, new ProductState("Naranja", R.drawable.naranja));
        productStates.put(R.id.card_manzana, new ProductState("Manzana", R.drawable.manzana));
        productStates.put(R.id.card_platano, new ProductState("Plátano", R.drawable.platano));
        productStates.put(R.id.card_aguacate, new ProductState("Aguacate", R.drawable.aguacate));
        productStates.put(R.id.card_pimiento, new ProductState("Pimiento", R.drawable.pimiento_naranja));
        productStates.put(R.id.card_brocoli, new ProductState("Brócoli", R.drawable.brocoli));
        productStates.put(R.id.card_leche, new ProductState("Leche", R.drawable.leche));
        productStates.put(R.id.card_queso, new ProductState("Queso", R.drawable.queso));
        productStates.put(R.id.card_huevos, new ProductState("Huevos", R.drawable.huevo_duro));
        productStates.put(R.id.card_pollo, new ProductState("Pollo", R.drawable.pollo));
        productStates.put(R.id.card_carne, new ProductState("Carne", R.drawable.carne));
        productStates.put(R.id.card_pescado, new ProductState("Pescado", R.drawable.pescado));
        productStates.put(R.id.card_arroz, new ProductState("Arroz", R.drawable.arroz));
        productStates.put(R.id.card_pasta, new ProductState("Pasta", R.drawable.pasta));
    }

    private void setupProductCards() {
        for (Integer cardId : productStates.keySet()) {
            View card = findViewById(cardId);
            if (card != null) {
                card.setOnClickListener(v -> onProductCardClicked(cardId));
            }
        }
    }

    private void onProductCardClicked(int cardId) {
        if (selectedCardId == cardId) {
            DeselectCurrentCard();
            hideBottomPanel();
            selectedCardId = -1;
            currentProduct = null;
        } else {
            if (selectedCardId != -1) {
                View prevCard = findViewById(selectedCardId);
                if (prevCard != null) {
                    prevCard.setBackgroundResource(R.drawable.ingredient_item_background);
                }
            }
            selectedCardId = cardId;
            View newCard = findViewById(cardId);
            if (newCard != null) {
                newCard.setBackgroundResource(R.drawable.selected_ingredient_card);
                scrollViewBuscarLista.post(() -> {
                    int cardTop = newCard.getTop();
                    scrollViewBuscarLista.smoothScrollTo(0, Math.max(0, cardTop - 100));
                });
            }

            currentProduct = productStates.get(cardId);
            if (currentProduct != null) {
                ivPanelIcon.setImageResource(currentProduct.iconResId);
                tvPanelName.setText(currentProduct.name);
                updateQuantityDisplay();
                updateUnitChipsUI();
                showBottomPanel();
            }
        }
    }

    private void showBottomPanel() {
        bottomPanel.setVisibility(View.VISIBLE);
        bottomPanel.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                int panelHeight = bottomPanel.getHeight();
                if (panelHeight > 0) {
                    ViewGroup.LayoutParams params = spacerBottom.getLayoutParams();
                    params.height = panelHeight;
                    spacerBottom.setLayoutParams(params);
                    bottomPanel.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                }
            }
        });
    }

    private void hideBottomPanel() {
        bottomPanel.setVisibility(View.GONE);
        ViewGroup.LayoutParams params = spacerBottom.getLayoutParams();
        params.height = 0;
        spacerBottom.setLayoutParams(params);
    }

    private void DeselectCurrentCard() {
        if (selectedCardId != -1) {
            View card = findViewById(selectedCardId);
            if (card != null) {
                card.setBackgroundResource(R.drawable.ingredient_item_background);
            }
        }
    }

    private void setupUnitChips() {
        TextView[] chips = {chipUds, chipG, chipMl, chipKg, chipL};
        String[] units = {"uds", "g", "ml", "kg", "L"};

        for (int i = 0; i < chips.length; i++) {
            final String unit = units[i];
            chips[i].setOnClickListener(v -> {
                if (currentProduct != null) {
                    currentProduct.unit = unit;
                    updateUnitChipsUI();
                    updateQuantityDisplay();
                }
            });
        }
    }

    private void updateUnitChipsUI() {
        if (currentProduct == null) return;
        TextView[] chips = {chipUds, chipG, chipMl, chipKg, chipL};
        String[] units = {"uds", "g", "ml", "kg", "L"};

        for (int i = 0; i < chips.length; i++) {
            if (units[i].equals(currentProduct.unit)) {
                chips[i].setBackgroundResource(R.drawable.chip_unit_active);
                chips[i].setTextColor(ContextCompat.getColor(this, R.color.white));
            } else {
                chips[i].setBackgroundResource(R.drawable.chip_unit_inactive);
                chips[i].setTextColor(ContextCompat.getColor(this, R.color.text_grey));
            }
        }
    }

    private void setupKeypad() {
        int[] keyIds = {
                R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3,
                R.id.key_4, R.id.key_5, R.id.key_6, R.id.key_7,
                R.id.key_8, R.id.key_9
        };

        for (int id : keyIds) {
            TextView key = findViewById(id);
            if (key != null) {
                String digit = key.getText().toString();
                key.setOnClickListener(v -> appendDigit(digit));
            }
        }

        TextView keyDel = findViewById(R.id.key_del);
        if (keyDel != null) {
            keyDel.setOnClickListener(v -> deleteDigit());
        }

        TextView keyOk = findViewById(R.id.key_ok);
        if (keyOk != null) {
            keyOk.setOnClickListener(v -> guardarProductoBuscarLista());
        }
    }

    private void guardarEnNevera(String nombre, double cantidad, String unidad, String categoria) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Usuario no autenticado", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = user.getUid();
        DatabaseReference neveraRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera");

        String catFinal = NeveraUtils.esCategoriaGenerica(categoria) ? NeveraUtils.clasificarCategoria(nombre) : categoria;
        NeveraUtils.NuevoIngrediente item = new NeveraUtils.NuevoIngrediente(nombre, cantidad, unidad, catFinal);

        NeveraUtils.agregarIngredientes(neveraRef, Collections.singletonList(item), new NeveraUtils.Callback() {
            @Override
            public void onSuccess(int creados, int actualizados) {
                String capNombre = NeveraUtils.capitalizar(nombre);
                String msg;
                if (actualizados > 0) {
                    msg = "Se sumó la cantidad a " + capNombre + " en tu nevera";
                } else {
                    msg = capNombre + " agregado a tu nevera";
                }
                Toast.makeText(agregar_manualmente.this, msg, Toast.LENGTH_SHORT).show();
                startActivity(new Intent(agregar_manualmente.this, Nevera.class));
                finish();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(agregar_manualmente.this, "Error al guardar ingrediente", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void guardarProductoBuscarLista() {
        if (currentProduct == null) {
            Toast.makeText(this, "Selecciona un alimento de la lista", Toast.LENGTH_SHORT).show();
            return;
        }

        double cantidadVal;
        try {
            cantidadVal = Double.parseDouble(currentProduct.quantity);
        } catch (NumberFormatException e) {
            cantidadVal = 1.0;
        }

        String unit = currentProduct.unit != null ? currentProduct.unit : "uds";
        String cat = NeveraUtils.clasificarCategoria(currentProduct.name);

        guardarEnNevera(currentProduct.name, cantidadVal, unit, cat);
    }

    private void guardarProductoManual() {
        hideKeyboard(etManualName);
        String name = etManualName != null ? etManualName.getText().toString().trim() : "";
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(this, "Ingresa el nombre del producto", Toast.LENGTH_SHORT).show();
            return;
        }

        String cantStr = etManualQuantity != null ? etManualQuantity.getText().toString().trim() : "1";
        if (cantStr.isEmpty()) cantStr = "1";

        double cantidadVal;
        try {
            cantidadVal = Double.parseDouble(cantStr);
        } catch (NumberFormatException e) {
            cantidadVal = 1.0;
        }

        String cat = selectedManualCategory;
        if (NeveraUtils.esCategoriaGenerica(cat)) {
            cat = NeveraUtils.clasificarCategoria(name);
        }

        guardarEnNevera(name, cantidadVal, selectedManualUnit != null ? selectedManualUnit : "uds", cat);
    }

    private void appendDigit(String digit) {
        if (currentProduct == null) return;
        if (currentProduct.quantity.equals("1")) {
            currentProduct.quantity = digit;
        } else {
            currentProduct.quantity += digit;
        }
        updateQuantityDisplay();
    }

    private void deleteDigit() {
        if (currentProduct == null) return;
        if (currentProduct.quantity.length() > 1) {
            currentProduct.quantity = currentProduct.quantity.substring(0, currentProduct.quantity.length() - 1);
        } else {
            currentProduct.quantity = "1";
        }
        updateQuantityDisplay();
    }

    private void updateQuantityDisplay() {
        if (currentProduct != null) {
            tvPanelQuantity.setText(currentProduct.quantity + " " + currentProduct.unit);
        }
    }

    private void showBuscarListaView() {
        layoutBuscarListaContent.setVisibility(View.VISIBLE);
        layoutEscribirManualmenteContent.setVisibility(View.GONE);

        tabBuscarLista.setBackgroundResource(R.drawable.filter_chip_active);
        tvTabSearchText.setTextColor(ContextCompat.getColor(this, R.color.primary_green));
        ivTabSearchIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_green));

        tabEscribirManualmente.setBackgroundResource(android.R.color.transparent);
        tvTabManualText.setTextColor(ContextCompat.getColor(this, R.color.white));
        ivTabManualIcon.setColorFilter(ContextCompat.getColor(this, R.color.white));
    }

    private void showEscribirManualmenteView() {
        layoutBuscarListaContent.setVisibility(View.GONE);
        layoutEscribirManualmenteContent.setVisibility(View.VISIBLE);

        hideBottomPanel();
        DeselectCurrentCard();
        selectedCardId = -1;
        currentProduct = null;

        tabBuscarLista.setBackgroundResource(android.R.color.transparent);
        tvTabSearchText.setTextColor(ContextCompat.getColor(this, R.color.white));
        ivTabSearchIcon.setColorFilter(ContextCompat.getColor(this, R.color.white));

        tabEscribirManualmente.setBackgroundResource(R.drawable.filter_chip_active);
        tvTabManualText.setTextColor(ContextCompat.getColor(this, R.color.primary_green));
        ivTabManualIcon.setColorFilter(ContextCompat.getColor(this, R.color.white));
    }
}

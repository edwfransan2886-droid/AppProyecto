package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import kotlin.Unit;

public class Detalle_receta extends AppCompatActivity {

    private ImageView ivRecipeHeader;
    private TextView tvRecipeTitle, tvRecipeTime, tvRecipeDifficulty, tvRecipePersonas;
    private TextView tvPercentageNum, tvIaStatus, tvIaSubstatus, tvBadgeIaGenerada;
    private LinearLayout containerAvailableIngredients, containerMissingIngredients, containerSteps;
    private View layoutPasosLoading, layoutPasosError;
    private MaterialButton btnReintentarPasos, btnAddToPlan, btnDondeComprar;
    private ImageButton btnBack, btnFavorite;

    private RecipeModel currentRecipe;
    private final Set<String> userFridgeIngredients = new HashSet<>();

    private DatabaseReference neveraRef, favRef;
    private ValueEventListener neveraListener, favListener;
    private boolean isFavorite = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_detalle_receta);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initRecipeModel();
        initViews();
        displayRecipeStaticInfo();
        cargarImagenYAtribucion();
        procesarPasosReceta();
        cargarNeveraYProcesar();
    }

    private void initRecipeModel() {
        Intent intent = getIntent();
        String recipeJson = intent != null ? intent.getStringExtra("RECIPE_JSON") : null;
        if (recipeJson != null && !recipeJson.trim().isEmpty()) {
            try {
                currentRecipe = RecipeModel.fromJson(new JSONObject(recipeJson));
            } catch (Exception e) {
                currentRecipe = null;
            }
        }

        if (currentRecipe == null && intent != null) {
            String recipeId = intent.getStringExtra("RECIPE_ID");
            if (recipeId != null) {
                currentRecipe = RecipeCatalog.getRecipeById(recipeId);
            }
        }

        if (currentRecipe == null) {
            currentRecipe = RecipeCatalog.getRecipes().get(0);
        }
    }

    private void initViews() {
        ivRecipeHeader = findViewById(R.id.iv_recipe_header);
        tvRecipeTitle = findViewById(R.id.tv_recipe_title);
        tvRecipeTime = findViewById(R.id.tv_recipe_time);
        tvRecipeDifficulty = findViewById(R.id.tv_recipe_difficulty);
        tvRecipePersonas = findViewById(R.id.tv_recipe_personas);
        tvBadgeIaGenerada = findViewById(R.id.tv_badge_ia_generada);

        tvPercentageNum = findViewById(R.id.tv_percentage_num);
        tvIaStatus = findViewById(R.id.tv_ia_status);
        tvIaSubstatus = findViewById(R.id.tv_ia_substatus);

        containerAvailableIngredients = findViewById(R.id.container_available_ingredients);
        containerMissingIngredients = findViewById(R.id.container_missing_ingredients);
        containerSteps = findViewById(R.id.container_steps);

        layoutPasosLoading = findViewById(R.id.layout_pasos_loading);
        layoutPasosError = findViewById(R.id.layout_pasos_error);
        btnReintentarPasos = findViewById(R.id.btn_reintentar_pasos);

        btnBack = findViewById(R.id.btn_back);
        btnFavorite = findViewById(R.id.btn_favorite);
        btnAddToPlan = findViewById(R.id.btn_add_to_plan);
        btnDondeComprar = findViewById(R.id.btn_donde_comprar);

        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        setupFavoriteButton();
        if (btnAddToPlan != null) {
            btnAddToPlan.setOnClickListener(v -> {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user == null) {
                    Toast.makeText(this, "Debes iniciar sesión", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (currentRecipe == null) return;

                String[] diasNombres = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
                int todayIndex = obtenerDiaHoy() - 1; // 0 to 6
                final int[] selectedDayIndex = {todayIndex};

                new AlertDialog.Builder(this)
                        .setTitle("Selecciona el día del plan")
                        .setSingleChoiceItems(diasNombres, todayIndex, (dialog, which) -> {
                            selectedDayIndex[0] = which;
                        })
                        .setPositiveButton("Agregar", (dialog, which) -> {
                            int diaSeleccionado = selectedDayIndex[0] + 1; // 1 to 7
                            String uid = user.getUid();
                            String planKey = diaSeleccionado + "_" + currentRecipe.id;
                            DatabaseReference planRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("planes").child(planKey);

                            planRef.addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    if (snapshot.exists()) {
                                        Toast.makeText(Detalle_receta.this, "Esta receta ya está en tu plan del " + getNombreDia(diaSeleccionado), Toast.LENGTH_SHORT).show();
                                    } else {
                                        Map<String, Object> planData = new HashMap<>();
                                        planData.put("id", currentRecipe.id);
                                        planData.put("nombre", currentRecipe.nombre);
                                        planData.put("fecha", System.currentTimeMillis());
                                        planData.put("dia", diaSeleccionado);
                                        if (currentRecipe.esIa) {
                                            planData.put("recipeJson", currentRecipe.toJson().toString());
                                        }

                                        planRef.setValue(planData)
                                                .addOnSuccessListener(aVoid -> Toast.makeText(Detalle_receta.this, "Añadida al plan semanal", Toast.LENGTH_SHORT).show())
                                                .addOnFailureListener(e -> Toast.makeText(Detalle_receta.this, "Error al añadir al plan", Toast.LENGTH_SHORT).show());
                                    }
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    Toast.makeText(Detalle_receta.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });
        }
        if (btnDondeComprar != null) {
            btnDondeComprar.setOnClickListener(v -> {
                ArrayList<String> faltantesList = new ArrayList<>();
                for (RecipeModel.RecipeIngredient ing : currentRecipe.ingredientes) {
                    if (!NeveraUtils.tieneIngrediente(ing.nombre, userFridgeIngredients)) {
                        faltantesList.add(ing.nombre);
                    }
                }
                Intent intent = new Intent(this, TiendasCercanas.class);
                intent.putStringArrayListExtra("FALTANTES", faltantesList);
                startActivity(intent);
            });
        }
        if (btnReintentarPasos != null) {
            btnReintentarPasos.setOnClickListener(v -> cargarPasosIa());
        }
    }

    private void displayRecipeStaticInfo() {
        if (currentRecipe == null) return;

        if (tvRecipeTitle != null) tvRecipeTitle.setText(currentRecipe.nombre);
        if (tvRecipeTime != null) tvRecipeTime.setText("🕒 " + currentRecipe.tiempoMinutos + " min");
        if (tvRecipeDifficulty != null) tvRecipeDifficulty.setText("📊 " + currentRecipe.dificultad);
        if (tvRecipePersonas != null) tvRecipePersonas.setText("👥 " + currentRecipe.personas + " personas");

        if (tvBadgeIaGenerada != null) {
            tvBadgeIaGenerada.setVisibility(currentRecipe.esIa ? View.VISIBLE : View.GONE);
        }
    }

    private void cargarImagenYAtribucion() {
        if (currentRecipe == null || ivRecipeHeader == null) return;

        if (currentRecipe.imagenResId != 0) {
            ivRecipeHeader.setImageResource(currentRecipe.imagenResId);
        } else {
            int placeholderRes = ImagenRecetaRepository.INSTANCE.getPlaceholderDrawableRes(currentRecipe.nombre);
            ivRecipeHeader.setImageResource(placeholderRes);

            ivRecipeHeader.setTag(currentRecipe.id);
            ImagenRecetaRepository.INSTANCE.obtenerImagen(this, currentRecipe.id, currentRecipe.q, currentRecipe.q2, currentRecipe.q3, currentRecipe.nombre, bitmap -> {
                if (bitmap != null && currentRecipe.id.equals(ivRecipeHeader.getTag())) {
                    ivRecipeHeader.setAlpha(0f);
                    ivRecipeHeader.setImageBitmap(bitmap);
                    ivRecipeHeader.animate().alpha(1f).setDuration(200).start();
                }
                return Unit.INSTANCE;
            });
        }
    }

    private void procesarPasosReceta() {
        if (currentRecipe == null) return;

        if (currentRecipe.pasos != null && !currentRecipe.pasos.isEmpty()) {
            mostrarPasos(currentRecipe.pasos);
        } else if (currentRecipe.esIa) {
            cargarPasosIa();
        } else {
            mostrarPasos(new ArrayList<>());
        }
    }

    private void cargarPasosIa() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            mostrarErrorPasos();
            return;
        }

        mostrarCargandoPasos();
        String uid = user.getUid();

        RecetasIaBridge.cargarPasos(this, uid, currentRecipe, pasos -> {
            if (pasos != null && !pasos.isEmpty()) {
                currentRecipe.pasos = pasos;
                mostrarPasos(pasos);
            } else {
                mostrarErrorPasos();
            }
        });
    }

    private void mostrarCargandoPasos() {
        if (layoutPasosLoading != null) layoutPasosLoading.setVisibility(View.VISIBLE);
        if (layoutPasosError != null) layoutPasosError.setVisibility(View.GONE);
        if (containerSteps != null) containerSteps.setVisibility(View.GONE);
    }

    private void mostrarErrorPasos() {
        TextView tvPasosError = findViewById(R.id.tv_pasos_error);
        if (tvPasosError != null) {
            tvPasosError.setText(AvisoConexion.hayInternetVerificado()
                    ? R.string.error_pasos_receta
                    : R.string.sin_conexion_pasos);
        }
        if (layoutPasosLoading != null) layoutPasosLoading.setVisibility(View.GONE);
        if (layoutPasosError != null) layoutPasosError.setVisibility(View.VISIBLE);
        if (containerSteps != null) containerSteps.setVisibility(View.GONE);
    }

    private void mostrarPasos(List<String> pasos) {
        if (layoutPasosLoading != null) layoutPasosLoading.setVisibility(View.GONE);
        if (layoutPasosError != null) layoutPasosError.setVisibility(View.GONE);
        if (containerSteps == null) return;

        containerSteps.removeAllViews();
        containerSteps.setVisibility(View.VISIBLE);

        if (pasos == null || pasos.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("No hay pasos disponibles para esta receta.");
            tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.text_grey));
            tvEmpty.setPadding(0, 8, 0, 8);
            containerSteps.addView(tvEmpty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        int stepNum = 1;
        for (String paso : pasos) {
            View stepView = inflater.inflate(R.layout.item_detalle_paso, containerSteps, false);
            TextView tvNum = stepView.findViewById(R.id.tv_step_number);
            TextView tvText = stepView.findViewById(R.id.tv_step_text);

            if (tvNum != null) tvNum.setText(String.valueOf(stepNum));
            if (tvText != null) tvText.setText(paso);

            containerSteps.addView(stepView);
            stepNum++;
        }
    }

    private void cargarNeveraYProcesar() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            userFridgeIngredients.clear();
            procesarIngredientesYPorcentaje();
            return;
        }

        String uid = user.getUid();
        neveraRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera");

        if (neveraListener != null) {
            neveraRef.removeEventListener(neveraListener);
        }

        neveraListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userFridgeIngredients.clear();
                if (snapshot.exists()) {
                    for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                        String nombre = itemSnapshot.child("nombre").getValue(String.class);
                        if (nombre != null && !nombre.trim().isEmpty()) {
                            userFridgeIngredients.add(NeveraUtils.normalizarClave(nombre));
                        }
                    }
                }
                procesarIngredientesYPorcentaje();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                userFridgeIngredients.clear();
                procesarIngredientesYPorcentaje();
            }
        };

        neveraRef.addValueEventListener(neveraListener);
    }

    private void procesarIngredientesYPorcentaje() {
        if (currentRecipe == null) return;

        List<RecipeModel.RecipeIngredient> availableList = new ArrayList<>();
        List<RecipeModel.RecipeIngredient> missingList = new ArrayList<>();

        for (RecipeModel.RecipeIngredient ing : currentRecipe.ingredientes) {
            if (NeveraUtils.tieneIngrediente(ing.nombre, userFridgeIngredients)) {
                availableList.add(ing);
            } else {
                missingList.add(ing);
            }
        }

        int totalCount = currentRecipe.ingredientes.size();
        int availableCount = availableList.size();
        int percentage = totalCount > 0 ? Math.round(((float) availableCount / totalCount) * 100) : 0;

        if (tvPercentageNum != null) tvPercentageNum.setText(percentage + "%");

        if (tvIaStatus != null) {
            if (percentage >= 70) {
                tvIaStatus.setText("¡Tienes la mayoría de ingredientes!");
            } else if (percentage >= 40) {
                tvIaStatus.setText("Te faltan algunos ingredientes");
            } else {
                tvIaStatus.setText("Te faltan varios ingredientes");
            }
        }

        if (tvIaSubstatus != null) {
            tvIaSubstatus.setText("Tienes " + availableCount + " de " + totalCount + " ingredientes");
        }

        LayoutInflater inflater = LayoutInflater.from(this);

        // Render Available Ingredients
        if (containerAvailableIngredients != null) {
            containerAvailableIngredients.removeAllViews();
            if (availableList.isEmpty()) {
                TextView tvEmpty = new TextView(this);
                tvEmpty.setText("No tienes ningún ingrediente de esta receta en tu nevera.");
                tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.text_grey));
                tvEmpty.setPadding(0, 8, 0, 8);
                containerAvailableIngredients.addView(tvEmpty);
            } else {
                for (RecipeModel.RecipeIngredient ing : availableList) {
                    View itemView = inflater.inflate(R.layout.item_detalle_ingrediente_disponible, containerAvailableIngredients, false);
                    TextView tvName = itemView.findViewById(R.id.tv_name);
                    TextView tvQty = itemView.findViewById(R.id.tv_qty);
                    ImageView ivIcon = itemView.findViewById(R.id.iv_icon);

                    if (tvName != null) tvName.setText(ing.nombre);
                    if (tvQty != null) tvQty.setText(ing.cantidadRequerida);
                    if (ivIcon != null) ivIcon.setImageResource(IconosAlimentos.iconoPara(this, ing.nombre));

                    containerAvailableIngredients.addView(itemView);
                }
            }
        }

        // Render Missing Ingredients
        if (btnDondeComprar != null) {
            if (missingList.isEmpty()) {
                btnDondeComprar.setVisibility(View.GONE);
            } else {
                btnDondeComprar.setVisibility(View.VISIBLE);
            }
        }

        if (containerMissingIngredients != null) {
            containerMissingIngredients.removeAllViews();
            if (missingList.isEmpty()) {
                TextView tvEmpty = new TextView(this);
                tvEmpty.setText("¡Tienes todos los ingredientes necesarios!");
                tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.green_text));
                tvEmpty.setPadding(0, 8, 0, 8);
                containerMissingIngredients.addView(tvEmpty);
            } else {
                for (RecipeModel.RecipeIngredient ing : missingList) {
                    View itemView = inflater.inflate(R.layout.item_detalle_ingrediente_faltante, containerMissingIngredients, false);
                    TextView tvName = itemView.findViewById(R.id.tv_name);
                    TextView tvQty = itemView.findViewById(R.id.tv_qty);
                    ImageView ivIcon = itemView.findViewById(R.id.iv_icon);

                    if (tvName != null) tvName.setText(ing.nombre);
                    if (tvQty != null) tvQty.setText(ing.cantidadRequerida);
                    if (ivIcon != null) ivIcon.setImageResource(IconosAlimentos.iconoPara(this, ing.nombre));

                    containerMissingIngredients.addView(itemView);
                }

                // Botón "Agregar faltantes a mi lista"
                MaterialButton btnAddMissing = new MaterialButton(this);
                btnAddMissing.setText(R.string.btn_add_missing_to_shopping_list);
                btnAddMissing.setBackgroundColor(ContextCompat.getColor(this, R.color.primary_green));
                btnAddMissing.setTextColor(ContextCompat.getColor(this, R.color.white));
                btnAddMissing.setCornerRadius((int) (16 * getResources().getDisplayMetrics().density));

                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (int) (56 * getResources().getDisplayMetrics().density)
                );
                params.setMargins(0, (int) (12 * getResources().getDisplayMetrics().density), 0, 0);
                btnAddMissing.setLayoutParams(params);

                btnAddMissing.setOnClickListener(v -> agregarFaltantesAListaCompras(missingList));
                containerMissingIngredients.addView(btnAddMissing);
            }
        }
    }

    private void agregarFaltantesAListaCompras(List<RecipeModel.RecipeIngredient> missingList) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Snackbar.make(findViewById(R.id.main), "Debes iniciar sesión", Snackbar.LENGTH_SHORT).show();
            return;
        }

        if (missingList == null || missingList.isEmpty()) return;

        String uid = user.getUid();
        DatabaseReference shoppingRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("lista_compras");

        Map<String, Object> updates = new HashMap<>();
        for (RecipeModel.RecipeIngredient ing : missingList) {
            String key = NeveraUtils.normalizarClave(ing.nombre).replace(" ", "_");
            if (key.isEmpty()) key = "ing_" + System.currentTimeMillis();

            Map<String, Object> itemData = new HashMap<>();
            itemData.put("id", key);
            itemData.put("nombre", ing.nombre);
            itemData.put("cantidad", ing.cantidadRequerida);
            itemData.put("recetaOrigen", currentRecipe != null ? currentRecipe.nombre : "");
            itemData.put("comprado", false);
            itemData.put("fecha", System.currentTimeMillis());

            updates.put(key, itemData);
        }

        shoppingRef.updateChildren(updates).addOnSuccessListener(aVoid -> {
            Snackbar.make(findViewById(R.id.main), getString(R.string.snack_missing_added_to_shopping_list), Snackbar.LENGTH_SHORT).show();
        });
    }

    private int obtenerDiaHoy() {
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        switch (dayOfWeek) {
            case Calendar.MONDAY: return 1;
            case Calendar.TUESDAY: return 2;
            case Calendar.WEDNESDAY: return 3;
            case Calendar.THURSDAY: return 4;
            case Calendar.FRIDAY: return 5;
            case Calendar.SATURDAY: return 6;
            case Calendar.SUNDAY: default: return 7;
        }
    }

    private String getNombreDia(int dia) {
        switch (dia) {
            case 1: return "lunes";
            case 2: return "martes";
            case 3: return "miércoles";
            case 4: return "jueves";
            case 5: return "viernes";
            case 6: return "sábado";
            case 7: return "domingo";
            default: return "lunes";
        }
    }

    private void setupFavoriteButton() {
        if (btnFavorite == null || currentRecipe == null) return;

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            btnFavorite.setImageResource(android.R.drawable.btn_star_big_off);
            btnFavorite.setOnClickListener(v -> Snackbar.make(findViewById(R.id.main), "Debes iniciar sesión para guardar favoritas", Snackbar.LENGTH_SHORT).show());
            return;
        }

        String uid = user.getUid();
        favRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("favoritos").child(currentRecipe.id);

        if (favListener != null) {
            favRef.removeEventListener(favListener);
        }

        favListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                isFavorite = snapshot.exists();
                btnFavorite.setImageResource(isFavorite ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        favRef.addValueEventListener(favListener);

        btnFavorite.setOnClickListener(v -> {
            if (isFavorite) {
                favRef.removeValue().addOnSuccessListener(aVoid -> {
                    Snackbar.make(findViewById(R.id.main), getString(R.string.snack_fav_removed), Snackbar.LENGTH_SHORT).show();
                });
            } else {
                Map<String, Object> favData = new HashMap<>();
                favData.put("id", currentRecipe.id);
                favData.put("nombre", currentRecipe.nombre);
                favData.put("esIa", currentRecipe.esIa);
                if (currentRecipe.esIa) {
                    favData.put("recipeJson", currentRecipe.toJson().toString());
                }
                favRef.setValue(favData).addOnSuccessListener(aVoid -> {
                    Snackbar.make(findViewById(R.id.main), getString(R.string.snack_fav_added), Snackbar.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (neveraRef != null && neveraListener != null) {
            neveraRef.removeEventListener(neveraListener);
        }
        if (favRef != null && favListener != null) {
            favRef.removeEventListener(favListener);
        }
    }
}

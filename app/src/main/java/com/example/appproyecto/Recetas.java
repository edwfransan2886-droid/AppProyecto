package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import kotlin.Unit;

public class Recetas extends AppCompatActivity {

    private LinearLayout containerRecetas;
    private TextView tvEmptyRecetas, tvAvisoRespaldo, tvErrorMensaje;
    private TextView chipTodas, chipRapidas, chipVegetarianas, chipPollo;
    private MaterialButton btnGenerarNuevas, btnReintentar, btnAgregarIngredientes;
    private View layoutLoading, layoutError, layoutNeveraVacia, scrollRecetas;

    private int activeFilter = 0; // 0: Todas, 1: Rápidas, 2: Vegetarianas, 3: Con pollo
    private final Set<String> userFridgeIngredients = new HashSet<>();
    private final List<String> userFridgeIngredientsRaw = new ArrayList<>();
    private final List<ScoredRecipe> currentScoredRecipes = new ArrayList<>();

    private List<RecipeModel> loadedIaRecipes = new ArrayList<>();
    private boolean isUsingFallback = false;
    private boolean isGenerating = false;
    private boolean initialGenerationTriggered = false;

    private DatabaseReference neveraRef, recetasIaRef;
    private ValueEventListener neveraListener, recetasIaListener;

    public static class ScoredRecipe implements Comparable<ScoredRecipe> {
        public RecipeModel recipe;
        public int percentage;
        public int availableCount;
        public int totalCount;

        public ScoredRecipe(RecipeModel recipe, int percentage, int availableCount, int totalCount) {
            this.recipe = recipe;
            this.percentage = percentage;
            this.availableCount = availableCount;
            this.totalCount = totalCount;
        }

        @Override
        public int compareTo(ScoredRecipe o) {
            int cmp = Integer.compare(o.percentage, this.percentage);
            if (cmp != 0) return cmp;
            return Long.compare(o.recipe.fecha, this.recipe.fecha);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_recetas);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupFilterChips();
        setupBottomNav();
        setupListeners();
        setupBackNavigation();
        cargarNeveraYEscuchar();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent intent = new Intent(Recetas.this, Inicio.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
            }
        });
    }

    private void initViews() {
        containerRecetas = findViewById(R.id.container_recetas);
        tvEmptyRecetas = findViewById(R.id.tv_empty_recetas);
        tvAvisoRespaldo = findViewById(R.id.tv_aviso_respaldo);
        tvErrorMensaje = findViewById(R.id.tv_error_recetas_mensaje);

        btnGenerarNuevas = findViewById(R.id.btn_generar_nuevas);
        btnReintentar = findViewById(R.id.btn_reintentar_recetas);
        btnAgregarIngredientes = findViewById(R.id.btn_agregar_ingredientes);

        layoutLoading = findViewById(R.id.layout_loading_recetas);
        layoutError = findViewById(R.id.layout_error_recetas);
        layoutNeveraVacia = findViewById(R.id.layout_nevera_vacia);
        scrollRecetas = findViewById(R.id.scroll_recetas);

        chipTodas = findViewById(R.id.chip_filter_todas);
        chipRapidas = findViewById(R.id.chip_filter_rapidas);
        chipVegetarianas = findViewById(R.id.chip_filter_vegetarianas);
        chipPollo = findViewById(R.id.chip_filter_pollo);
    }

    private void setupListeners() {
        if (btnGenerarNuevas != null) {
            btnGenerarNuevas.setOnClickListener(v -> solicitarGeneracionRecetas(true));
        }

        if (btnReintentar != null) {
            btnReintentar.setOnClickListener(v -> solicitarGeneracionRecetas(true));
        }

        if (btnAgregarIngredientes != null) {
            btnAgregarIngredientes.setOnClickListener(v -> {
                startActivity(new Intent(Recetas.this, agregar_manualmente.class));
            });
        }
    }

    private void setupFilterChips() {
        if (chipTodas != null) chipTodas.setOnClickListener(v -> applyFilter(0));
        if (chipRapidas != null) chipRapidas.setOnClickListener(v -> applyFilter(1));
        if (chipVegetarianas != null) chipVegetarianas.setOnClickListener(v -> applyFilter(2));
        if (chipPollo != null) chipPollo.setOnClickListener(v -> applyFilter(3));
    }

    private void applyFilter(int filterType) {
        activeFilter = filterType;

        TextView[] chips = {chipTodas, chipRapidas, chipVegetarianas, chipPollo};
        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) {
                if (i == filterType) {
                    chips[i].setBackgroundResource(R.drawable.filter_chip_active);
                    chips[i].setTextColor(ContextCompat.getColor(this, R.color.primary_green));
                } else {
                    chips[i].setBackgroundResource(R.drawable.filter_chip_inactive);
                    chips[i].setTextColor(ContextCompat.getColor(this, R.color.white));
                }
            }
        }

        renderRecipes();
    }

    private void cargarNeveraYEscuchar() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            mostrarNeveraVacia();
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
                userFridgeIngredientsRaw.clear();

                if (snapshot.exists()) {
                    for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                        String nombre = itemSnapshot.child("nombre").getValue(String.class);
                        if (nombre != null && !nombre.trim().isEmpty()) {
                            userFridgeIngredients.add(NeveraUtils.normalizarClave(nombre));
                            userFridgeIngredientsRaw.add(nombre.trim());
                        }
                    }
                }

                if (userFridgeIngredientsRaw.isEmpty()) {
                    mostrarNeveraVacia();
                } else {
                    escucharHistorialRecetasIa(uid);
                    if (!initialGenerationTriggered) {
                        initialGenerationTriggered = true;
                        solicitarGeneracionRecetas(false);
                    } else {
                        recalcularYOrdenarRecetas();
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (userFridgeIngredientsRaw.isEmpty()) {
                    mostrarNeveraVacia();
                }
            }
        };

        neveraRef.addValueEventListener(neveraListener);
    }

    private void escucharHistorialRecetasIa(String uid) {
        recetasIaRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("recetas_ia");

        if (recetasIaListener != null) {
            recetasIaRef.removeEventListener(recetasIaListener);
        }

        recetasIaListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                loadedIaRecipes.clear();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String key = child.getKey();
                        if (key == null || key.equals("lista") || key.equals("pasos") || key.equals("imagenes_v3")) continue;

                        RecipeModel model = RecipeModel.fromDataSnapshot(child);
                        if (model != null && model.nombre != null && !model.nombre.trim().isEmpty()) {
                            loadedIaRecipes.add(model);
                        }
                    }
                }
                // Sort IA recipes newest first
                Collections.sort(loadedIaRecipes, (r1, r2) -> Long.compare(r2.fecha, r1.fecha));
                recalcularYOrdenarRecetas();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        recetasIaRef.addValueEventListener(recetasIaListener);
    }

    private void mostrarNeveraVacia() {
        if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
        if (layoutError != null) layoutError.setVisibility(View.GONE);
        if (scrollRecetas != null) scrollRecetas.setVisibility(View.GONE);
        if (layoutNeveraVacia != null) layoutNeveraVacia.setVisibility(View.VISIBLE);
    }

    private void solicitarGeneracionRecetas(boolean forceRefresh) {
        if (isGenerating) return;

        // Sin internet no se pueden crear recetas nuevas: se muestran las guardadas
        if (forceRefresh && !AvisoConexion.hayInternetVerificado()) {
            android.widget.Toast.makeText(this, R.string.sin_conexion_recetas_nuevas, android.widget.Toast.LENGTH_LONG).show();
            forceRefresh = false;
            if (!loadedIaRecipes.isEmpty()) {
                recalcularYOrdenarRecetas();
                return;
            }
        }

        if (userFridgeIngredientsRaw.isEmpty()) {
            mostrarNeveraVacia();
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            mostrarNeveraVacia();
            return;
        }

        isGenerating = true;
        mostrarEstadoCargando();

        String uid = user.getUid();

        RecetasIaBridge.cargarRecetas(this, uid, userFridgeIngredientsRaw, forceRefresh, recetas -> {
            isGenerating = false;
            if (recetas != null && !recetas.isEmpty()) {
                loadedIaRecipes = new ArrayList<>(recetas);
                isUsingFallback = false;
                recalcularYOrdenarRecetas();
            } else if (loadedIaRecipes.isEmpty()) {
                loadedIaRecipes = RecipeCatalog.getRecipes();
                isUsingFallback = true;
                recalcularYOrdenarRecetas();
            } else {
                recalcularYOrdenarRecetas();
            }
        });
    }

    private void mostrarEstadoCargando() {
        if (layoutLoading != null) layoutLoading.setVisibility(View.VISIBLE);
        if (layoutError != null) layoutError.setVisibility(View.GONE);
        if (layoutNeveraVacia != null) layoutNeveraVacia.setVisibility(View.GONE);
        if (scrollRecetas != null) scrollRecetas.setVisibility(View.GONE);
    }

    private void recalcularYOrdenarRecetas() {
        currentScoredRecipes.clear();

        List<RecipeModel> baseList = new ArrayList<>(loadedIaRecipes);
        for (RecipeModel catRec : RecipeCatalog.getRecipes()) {
            boolean alreadyPresent = false;
            for (RecipeModel iaRec : loadedIaRecipes) {
                if (iaRec.id.equals(catRec.id)) {
                    alreadyPresent = true;
                    break;
                }
            }
            if (!alreadyPresent) {
                baseList.add(catRec);
            }
        }

        for (RecipeModel recipe : baseList) {
            int availableCount = 0;
            int totalCount = recipe.ingredientes.size();

            for (RecipeModel.RecipeIngredient reqIng : recipe.ingredientes) {
                if (NeveraUtils.tieneIngrediente(reqIng.nombre, userFridgeIngredients)) {
                    availableCount++;
                }
            }

            int percentage = totalCount > 0 ? Math.round(((float) availableCount / totalCount) * 100) : 0;
            currentScoredRecipes.add(new ScoredRecipe(recipe, percentage, availableCount, totalCount));
        }

        Collections.sort(currentScoredRecipes);

        if (layoutLoading != null) layoutLoading.setVisibility(View.GONE);
        if (layoutError != null) layoutError.setVisibility(View.GONE);
        if (layoutNeveraVacia != null) layoutNeveraVacia.setVisibility(View.GONE);
        if (scrollRecetas != null) scrollRecetas.setVisibility(View.VISIBLE);

        if (tvAvisoRespaldo != null) {
            tvAvisoRespaldo.setVisibility(isUsingFallback ? View.VISIBLE : View.GONE);
        }

        renderRecipes();
    }

    private void renderRecipes() {
        if (containerRecetas == null) return;

        containerRecetas.removeAllViews();
        List<ScoredRecipe> filteredList = new ArrayList<>();

        for (ScoredRecipe sr : currentScoredRecipes) {
            RecipeModel r = sr.recipe;
            boolean matches = false;

            switch (activeFilter) {
                case 0:
                    matches = true;
                    break;
                case 1:
                    matches = r.esRapida;
                    break;
                case 2:
                    matches = r.esVegetariana;
                    break;
                case 3:
                    matches = r.nombre.toLowerCase().contains("pollo") || recipeContainsIngredient(r, "pollo");
                    break;
            }

            if (matches) {
                filteredList.add(sr);
            }
        }

        if (filteredList.isEmpty()) {
            if (tvEmptyRecetas != null) tvEmptyRecetas.setVisibility(View.VISIBLE);
            containerRecetas.setVisibility(View.GONE);
            return;
        }

        if (tvEmptyRecetas != null) tvEmptyRecetas.setVisibility(View.GONE);
        containerRecetas.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(this);

        for (ScoredRecipe sr : filteredList) {
            RecipeModel recipe = sr.recipe;
            View cardView = inflater.inflate(R.layout.item_receta_sugerida, containerRecetas, false);

            ImageView ivImage = cardView.findViewById(R.id.iv_recipe_image);
            TextView tvTime = cardView.findViewById(R.id.tv_recipe_time);
            TextView tvPercentage = cardView.findViewById(R.id.tv_recipe_percentage);
            TextView tvName = cardView.findViewById(R.id.tv_recipe_name);
            TextView tvDifficulty = cardView.findViewById(R.id.tv_recipe_difficulty);
            TextView tvIaBadge = cardView.findViewById(R.id.tv_ia_badge);
            MaterialButton btnViewRecipe = cardView.findViewById(R.id.btn_view_recipe);
            View btnMoreOptions = cardView.findViewById(R.id.btn_more_options);

            if (tvIaBadge != null) {
                tvIaBadge.setVisibility(recipe.esIa ? View.VISIBLE : View.GONE);
            }

            if (btnMoreOptions != null) {
                btnMoreOptions.setVisibility(recipe.esIa ? View.VISIBLE : View.GONE);
                if (recipe.esIa) {
                    btnMoreOptions.setOnClickListener(v -> {
                        PopupMenu popup = new PopupMenu(this, btnMoreOptions);
                        popup.getMenu().add("Eliminar del historial");
                        popup.setOnMenuItemClickListener(menuItem -> {
                            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                            if (user != null) {
                                new MaterialAlertDialogBuilder(this)
                                        .setTitle("Eliminar receta")
                                        .setMessage("¿Deseas eliminar '" + recipe.nombre + "' de tu historial de recetas?")
                                        .setPositiveButton(R.string.btn_delete, (dialog, which) -> {
                                            String uid = user.getUid();
                                            RecetasIaRepository.INSTANCE.eliminarRecetaDeHistorial(uid, recipe.id);
                                            Snackbar.make(findViewById(R.id.main), "Receta eliminada del historial", Snackbar.LENGTH_SHORT).show();
                                        })
                                        .setNegativeButton(R.string.btn_cancel, null)
                                        .show();
                            }
                            return true;
                        });
                        popup.show();
                    });
                }
            }

            if (ivImage != null) {
                if (recipe.imagenResId != 0) {
                    ivImage.setImageResource(recipe.imagenResId);
                } else {
                    int imgRes = ImagenesLocales.obtenerImagenRes(this, recipe.nombre);
                    ivImage.setImageResource(imgRes);
                }
            }

            if (tvTime != null) tvTime.setText("🕒 " + recipe.tiempoMinutos + " min");
            if (tvName != null) tvName.setText(recipe.nombre);
            if (tvDifficulty != null) tvDifficulty.setText(recipe.dificultad);

            if (tvPercentage != null) {
                tvPercentage.setText(sr.percentage + "% de tus ingredientes");

                if (sr.percentage >= 70) {
                    tvPercentage.setBackgroundResource(R.drawable.percentage_badge_bg);
                } else if (sr.percentage >= 40) {
                    tvPercentage.setBackgroundResource(R.drawable.percentage_badge_bg);
                    tvPercentage.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.percentage_orange));
                } else {
                    tvPercentage.setBackgroundResource(R.drawable.percentage_badge_bg);
                    tvPercentage.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.text_grey));
                }
            }

            if (btnViewRecipe != null) {
                btnViewRecipe.setOnClickListener(v -> {
                    Intent intent = new Intent(Recetas.this, Detalle_receta.class);
                    if (recipe.esIa) {
                        intent.putExtra("RECIPE_JSON", recipe.toJson().toString());
                    } else {
                        intent.putExtra("RECIPE_ID", recipe.id);
                    }
                    startActivity(intent);
                });
            }

            // Pulsación larga para borrar receta de IA manualmente del historial
            if (recipe.esIa) {
                cardView.setOnLongClickListener(v -> {
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user == null) return false;

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Eliminar receta")
                            .setMessage("¿Deseas eliminar '" + recipe.nombre + "' de tu historial de recetas?")
                            .setPositiveButton(R.string.btn_delete, (dialog, which) -> {
                                String uid = user.getUid();
                                RecetasIaRepository.INSTANCE.eliminarRecetaDeHistorial(uid, recipe.id);
                                Snackbar.make(findViewById(R.id.main), "Receta eliminada del historial", Snackbar.LENGTH_SHORT).show();
                            })
                            .setNegativeButton(R.string.btn_cancel, null)
                            .show();
                    return true;
                });
            }

            containerRecetas.addView(cardView);
        }
    }

    private boolean recipeContainsIngredient(RecipeModel r, String keyword) {
        if (r.ingredientes == null) return false;
        for (RecipeModel.RecipeIngredient ing : r.ingredientes) {
            if (ing.nombre != null && ing.nombre.toLowerCase().contains(keyword)) return true;
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (neveraRef != null && neveraListener != null) {
            neveraRef.removeEventListener(neveraListener);
        }
        if (recetasIaRef != null && recetasIaListener != null) {
            recetasIaRef.removeEventListener(recetasIaListener);
        }
    }

    private void setupBottomNav() {
        findViewById(R.id.btn_nav_inicio).setOnClickListener(v -> {
            Intent intent = new Intent(this, Inicio.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_nevera).setOnClickListener(v -> {
            Intent intent = new Intent(this, Nevera.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_recetas).setOnClickListener(v -> {
            // Already here
        });

        findViewById(R.id.btn_nav_perfil).setOnClickListener(v -> {
            Intent intent = new Intent(this, Perfil.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });
    }
}

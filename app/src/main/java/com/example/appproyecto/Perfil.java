package com.example.appproyecto;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.LinkedHashMap;
import java.util.Map;

import kotlin.Unit;

public class Perfil extends AppCompatActivity {

    private TextView tvProfileName, tvProfileEmail;
    private TextView tvProfileRecipesCount, tvProfilePlansCount, tvProfileIngredientsCount;
    private ChipGroup cgPreferences;
    private Chip chipAddPreference;
    private LinearLayout containerFavorites, layoutEmptyFavorites;
    private View rowConfNotifications, rowConfAccount, rowConfAbout;
    private View rowModoOscuro;
    private MaterialSwitch switchModoOscuro;

    private DatabaseReference userRef, neveraRef, recetasIaRef, planesRef, prefRef, favRef;
    private ValueEventListener userListener, neveraListener, recetasIaListener, planesListener, prefListener, favListener;
    private DataSnapshot neveraSnapshot, recetasIaSnapshot, planesSnapshot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_perfil);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupBottomNav();
        setupLogout();
        setupConfigClickListeners();
        setupBackNavigation();
        cargarDatosFirebase();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent intent = new Intent(Perfil.this, Inicio.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
            }
        });
    }

    private void initViews() {
        tvProfileName = findViewById(R.id.tv_profile_name);
        tvProfileEmail = findViewById(R.id.tv_profile_email);
        tvProfileRecipesCount = findViewById(R.id.tv_profile_recipes_count);
        tvProfilePlansCount = findViewById(R.id.tv_profile_plans_count);
        tvProfileIngredientsCount = findViewById(R.id.tv_profile_ingredients_count);

        cgPreferences = findViewById(R.id.cg_preferences);
        chipAddPreference = findViewById(R.id.chip_add_preference);

        containerFavorites = findViewById(R.id.container_favorites);
        layoutEmptyFavorites = findViewById(R.id.layout_empty_favorites);

        rowConfNotifications = findViewById(R.id.row_conf_notifications);
        rowConfAccount = findViewById(R.id.row_conf_account);
        rowConfAbout = findViewById(R.id.row_conf_about);

        rowModoOscuro = findViewById(R.id.row_modo_oscuro);
        switchModoOscuro = findViewById(R.id.switch_modo_oscuro);

        if (switchModoOscuro != null && rowModoOscuro != null) {
            SharedPreferences prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
            boolean isDark;
            if (prefs.contains("modo_oscuro")) {
                isDark = prefs.getBoolean("modo_oscuro", false);
            } else {
                int currentNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                isDark = (currentNightMode == Configuration.UI_MODE_NIGHT_YES);
            }

            switchModoOscuro.setChecked(isDark);
            actualizarAccesibilidadModoOscuro(isDark);

            switchModoOscuro.setOnCheckedChangeListener((buttonView, isChecked) -> {
                prefs.edit().putBoolean("modo_oscuro", isChecked).apply();
                actualizarAccesibilidadModoOscuro(isChecked);
                AppCompatDelegate.setDefaultNightMode(isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
            });

            rowModoOscuro.setOnClickListener(v -> switchModoOscuro.toggle());
        }

        if (tvProfilePlansCount != null) {
            tvProfilePlansCount.setOnClickListener(v -> startActivity(new Intent(this, Plan_semanal.class)));
            View parent = (View) tvProfilePlansCount.getParent();
            if (parent != null) {
                parent.setOnClickListener(v -> startActivity(new Intent(this, Plan_semanal.class)));
            }
        }

        if (chipAddPreference != null) {
            chipAddPreference.setOnClickListener(v -> abrirDialogoAddPreferencia());
        }
    }

    private void actualizarAccesibilidadModoOscuro(boolean isChecked) {
        String stateDescription = getString(isChecked ? R.string.perfil_modo_oscuro_on : R.string.perfil_modo_oscuro_off);
        if (rowModoOscuro != null) {
            rowModoOscuro.setContentDescription(stateDescription);
        }
        if (switchModoOscuro != null) {
            switchModoOscuro.setContentDescription(stateDescription);
        }
    }

    private void setupConfigClickListeners() {
        View cardShopping = findViewById(R.id.card_shopping_list);
        if (cardShopping != null) {
            cardShopping.setOnClickListener(v -> startActivity(new Intent(this, ListaCompras.class)));
        }

        if (rowConfNotifications != null) {
            rowConfNotifications.setOnClickListener(v -> startActivity(new Intent(this, Notificaciones.class)));
        }

        if (rowConfAccount != null) {
            rowConfAccount.setOnClickListener(v -> startActivity(new Intent(this, CuentaPrivacidad.class)));
        }

        if (rowConfAbout != null) {
            rowConfAbout.setOnClickListener(v -> mostrarDialogoAcercaDe());
        }
    }

    private void mostrarDialogoAcercaDe() {
        String version = BuildConfig.VERSION_NAME;
        String mensaje = getString(R.string.about_description) + "\n\n"
                + getString(R.string.about_credits) + "\n"
                + "• " + getString(R.string.about_credit_maps) + "\n"
                + "• " + getString(R.string.about_credit_ai) + "\n\n"
                + getString(R.string.about_version, version);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.about_title)
                .setMessage(mensaje)
                .setPositiveButton(R.string.btn_accept, null)
                .show();
    }

    private void setupLogout() {
        View btnLogout = findViewById(R.id.btn_logout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_logout_title)
                        .setMessage(R.string.dialog_logout_msg)
                        .setPositiveButton(R.string.profile_logout, (dialog, which) -> {
                            FirebaseAuth.getInstance().signOut();
                            Toast.makeText(this, "Sesión cerrada", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(this, InicioSesion.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        })
                        .setNegativeButton(R.string.btn_cancel, null)
                        .show();
            });
        }
    }

    private void cargarDatosFirebase() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (tvProfileName != null) tvProfileName.setText("Usuario");
            if (tvProfileEmail != null) tvProfileEmail.setText("");
            if (tvProfileRecipesCount != null) tvProfileRecipesCount.setText("0");
            if (tvProfilePlansCount != null) tvProfilePlansCount.setText("0");
            if (tvProfileIngredientsCount != null) tvProfileIngredientsCount.setText("0");
            return;
        }

        if (tvProfileEmail != null) {
            tvProfileEmail.setText(user.getEmail() != null ? user.getEmail() : "");
        }

        String uid = user.getUid();
        DatabaseReference rootRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid);

        // 1. User Name
        userRef = rootRef.child("nombre");
        userListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String nombre = snapshot.getValue(String.class);
                if (nombre == null || nombre.trim().isEmpty()) {
                    nombre = user.getEmail() != null ? user.getEmail().split("@")[0] : "Usuario";
                }
                if (tvProfileName != null) {
                    tvProfileName.setText(nombre);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        userRef.addValueEventListener(userListener);

        // 2. Ingredients Count
        neveraRef = rootRef.child("nevera");
        neveraListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                neveraSnapshot = snapshot;
                actualizarContadores();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        neveraRef.addValueEventListener(neveraListener);

        // 3. Recipes Count
        recetasIaRef = rootRef.child("recetas_ia").child("lista");
        recetasIaListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                recetasIaSnapshot = snapshot;
                actualizarContadores();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        recetasIaRef.addValueEventListener(recetasIaListener);

        // 4. Plans Count
        planesRef = rootRef.child("planes");
        planesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                planesSnapshot = snapshot;
                actualizarContadores();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        planesRef.addValueEventListener(planesListener);

        // 5. Dietary Preferences
        prefRef = rootRef.child("preferencias");
        prefListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                renderizarPreferencias(snapshot, uid);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        prefRef.addValueEventListener(prefListener);

        // 6. Favorite Recipes
        favRef = rootRef.child("favoritos");
        favListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                renderizarFavoritos(snapshot);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        favRef.addValueEventListener(favListener);
    }

    private void actualizarContadores() {
        int ingCount = ContadoresUtils.contarIngredientes(neveraSnapshot);
        int recCount = ContadoresUtils.contarRecetas(neveraSnapshot, recetasIaSnapshot);
        int planCount = ContadoresUtils.contarPlanes(planesSnapshot);

        if (tvProfileIngredientsCount != null) tvProfileIngredientsCount.setText(String.valueOf(ingCount));
        if (tvProfileRecipesCount != null) tvProfileRecipesCount.setText(String.valueOf(recCount));
        if (tvProfilePlansCount != null) tvProfilePlansCount.setText(String.valueOf(planCount));
    }

    private void renderizarPreferencias(DataSnapshot snapshot, String uid) {
        if (cgPreferences == null) return;
        cgPreferences.removeAllViews();

        Map<String, Boolean> mapPrefs = new LinkedHashMap<>();
        mapPrefs.put("Vegetariana", false);
        mapPrefs.put("Sin gluten", false);
        mapPrefs.put("Sin lactosa", false);

        if (snapshot.exists()) {
            for (DataSnapshot child : snapshot.getChildren()) {
                String key = child.getKey();
                if (key == null) continue;
                Object valObj = child.getValue();
                boolean isChecked = ifBoolean(valObj);
                mapPrefs.put(key, isChecked);
            }
        }

        for (Map.Entry<String, Boolean> entry : mapPrefs.entrySet()) {
            String prefName = entry.getKey();
            boolean isSelected = entry.getValue();

            Chip chip = new Chip(this);
            chip.setText(prefName);
            chip.setCheckable(true);
            chip.setChecked(isSelected);

            aplicarEstiloChip(chip, isSelected);

            chip.setOnClickListener(v -> {
                boolean nuevoEstado = !isSelected;
                FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("preferencias").child(prefName).setValue(nuevoEstado);
            });

            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                new MaterialAlertDialogBuilder(Perfil.this)
                        .setTitle("Eliminar preferencia")
                        .setMessage("¿Deseas eliminar '" + prefName + "' de tus preferencias?")
                        .setPositiveButton(R.string.btn_delete, (dialog, which) -> {
                            FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("preferencias").child(prefName).removeValue();
                        })
                        .setNegativeButton(R.string.btn_cancel, null)
                        .show();
            });

            chip.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(Perfil.this)
                        .setTitle("Eliminar preferencia")
                        .setMessage("¿Deseas eliminar '" + prefName + "' de tus preferencias?")
                        .setPositiveButton(R.string.btn_delete, (dialog, which) -> {
                            FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("preferencias").child(prefName).removeValue();
                        })
                        .setNegativeButton(R.string.btn_cancel, null)
                        .show();
                return true;
            });

            cgPreferences.addView(chip);
        }
    }

    private boolean ifBoolean(Object obj) {
        if (obj instanceof Boolean) return (Boolean) obj;
        if (obj != null) return "true".equalsIgnoreCase(obj.toString());
        return false;
    }

    private void aplicarEstiloChip(Chip chip, boolean isSelected) {
        if (isSelected) {
            chip.setChipBackgroundColorResource(R.color.primary_green);
            chip.setTextColor(ContextCompat.getColor(this, R.color.white));
            chip.setCheckedIconVisible(true);
            chip.setChipIconTintResource(R.color.white);
        } else {
            chip.setChipBackgroundColorResource(R.color.light_green);
            chip.setTextColor(ContextCompat.getColor(this, R.color.green_text_strong));
            chip.setCheckedIconVisible(false);
        }
    }

    private void abrirDialogoAddPreferencia() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setBoxCornerRadii(24, 24, 24, 24);
        inputLayout.setHint(getString(R.string.dialog_add_pref_hint));

        int paddingPx = (int) (16 * getResources().getDisplayMetrics().density);
        inputLayout.setPadding(paddingPx, paddingPx / 2, paddingPx, 0);

        TextInputEditText editText = new TextInputEditText(inputLayout.getContext());
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        inputLayout.addView(editText);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_add_pref_title)
                .setView(inputLayout)
                .setPositiveButton(R.string.profile_add, (dialog, which) -> {
                    String nuevaPref = editText.getText() != null ? editText.getText().toString().trim() : "";
                    if (!nuevaPref.isEmpty()) {
                        String uid = user.getUid();
                        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("preferencias").child(nuevaPref).setValue(true);
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void renderizarFavoritos(DataSnapshot snapshot) {
        if (containerFavorites == null) return;
        containerFavorites.removeAllViews();

        if (!snapshot.exists() || snapshot.getChildrenCount() == 0) {
            if (layoutEmptyFavorites != null) layoutEmptyFavorites.setVisibility(View.VISIBLE);
            containerFavorites.setVisibility(View.GONE);
            return;
        }

        if (layoutEmptyFavorites != null) layoutEmptyFavorites.setVisibility(View.GONE);
        containerFavorites.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(this);
        long totalCount = snapshot.getChildrenCount();
        int index = 0;

        for (DataSnapshot child : snapshot.getChildren()) {
            index++;
            String id = child.child("id").getValue(String.class);
            String nombre = child.child("nombre").getValue(String.class);
            Boolean esIaObj = child.child("esIa").getValue(Boolean.class);
            boolean esIa = esIaObj != null && esIaObj;
            String recipeJson = child.child("recipeJson").getValue(String.class);

            View itemView = inflater.inflate(R.layout.item_perfil_favorito, containerFavorites, false);
            ImageView ivImage = itemView.findViewById(R.id.iv_fav_image);
            TextView tvTitle = itemView.findViewById(R.id.tv_fav_title);
            View divider = itemView.findViewById(R.id.divider_fav);

            if (tvTitle != null) tvTitle.setText(nombre != null ? nombre : "");
            if (divider != null) divider.setVisibility(index < totalCount ? View.VISIBLE : View.GONE);

            if (ivImage != null) {
                RecipeModel staticRecipe = RecipeCatalog.getRecipeById(id);
                if (staticRecipe != null && staticRecipe.imagenResId != 0) {
                    ivImage.setImageResource(staticRecipe.imagenResId);
                } else {
                    int placeholder = ImagenRecetaRepository.INSTANCE.getPlaceholderDrawableRes(nombre != null ? nombre : "");
                    ivImage.setImageResource(placeholder);

                    if (id != null && nombre != null) {
                        ivImage.setTag(id);
                        ImagenRecetaRepository.INSTANCE.obtenerImagen(this, id, "", "", "", nombre, bitmap -> {
                            if (bitmap != null && id.equals(ivImage.getTag())) {
                                ivImage.setImageBitmap(bitmap);
                            }
                            return Unit.INSTANCE;
                        });
                    }
                }
            }

            itemView.setOnClickListener(v -> {
                Intent intent = new Intent(Perfil.this, Detalle_receta.class);
                if (esIa && recipeJson != null && !recipeJson.trim().isEmpty()) {
                    intent.putExtra("RECIPE_JSON", recipeJson);
                } else if (id != null) {
                    intent.putExtra("RECIPE_ID", id);
                }
                startActivity(intent);
            });

            containerFavorites.addView(itemView);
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
            Intent intent = new Intent(this, Recetas.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_perfil).setOnClickListener(v -> {
            // Already here
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (userRef != null && userListener != null) {
            userRef.removeEventListener(userListener);
        }
        if (neveraRef != null && neveraListener != null) {
            neveraRef.removeEventListener(neveraListener);
        }
        if (recetasIaRef != null && recetasIaListener != null) {
            recetasIaRef.removeEventListener(recetasIaListener);
        }
        if (planesRef != null && planesListener != null) {
            planesRef.removeEventListener(planesListener);
        }
        if (prefRef != null && prefListener != null) {
            prefRef.removeEventListener(prefListener);
        }
        if (favRef != null && favListener != null) {
            favRef.removeEventListener(favListener);
        }
    }
}

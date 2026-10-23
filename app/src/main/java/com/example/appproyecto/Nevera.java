package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Nevera extends AppCompatActivity {

    private LinearLayout containerIngredientes;
    private View layoutEmptyNevera;
    private TextView tvSubtitle;
    private DatabaseReference neveraRef;
    private ValueEventListener neveraEventListener;

    private boolean consolidacionEnCurso = false;

    public static class IngredienteModel {
        public String pushId;
        public String nombre;
        public Object cantidad;
        public String unidad;
        public String categoria;

        public IngredienteModel(String pushId, String nombre, Object cantidad, String unidad, String categoria) {
            this.pushId = pushId;
            this.nombre = nombre;
            this.cantidad = cantidad;
            this.unidad = unidad;
            this.categoria = categoria;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_nevera);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupBottomNav();
        setupCameraFab();
        setupBackNavigation();
        cargarIngredientesDesdeFirebase();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent intent = new Intent(Nevera.this, Inicio.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
            }
        });
    }

    private void initViews() {
        containerIngredientes = findViewById(R.id.container_ingredientes);
        layoutEmptyNevera = findViewById(R.id.layout_empty_nevera);
        tvSubtitle = findViewById(R.id.tv_subtitle);
    }

    private void setupCameraFab() {
        View fabCamera = findViewById(R.id.fab_camera);
        if (fabCamera != null) {
            fabCamera.setOnClickListener(v -> startActivity(new Intent(this, EscanerIa.class)));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (neveraRef == null) {
            cargarIngredientesDesdeFirebase();
        }
    }

    private void cargarIngredientesDesdeFirebase() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (layoutEmptyNevera != null) layoutEmptyNevera.setVisibility(View.VISIBLE);
            if (containerIngredientes != null) containerIngredientes.setVisibility(View.GONE);
            if (tvSubtitle != null) tvSubtitle.setText("0 ingredientes");
            return;
        }

        String uid = user.getUid();
        neveraRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera");

        if (neveraEventListener != null) {
            neveraRef.removeEventListener(neveraEventListener);
        }

        neveraEventListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists() || snapshot.getChildrenCount() == 0) {
                    consolidacionEnCurso = false;
                    if (layoutEmptyNevera != null) layoutEmptyNevera.setVisibility(View.VISIBLE);
                    if (containerIngredientes != null) {
                        containerIngredientes.removeAllViews();
                        containerIngredientes.setVisibility(View.GONE);
                    }
                    if (tvSubtitle != null) tvSubtitle.setText("0 ingredientes");
                    return;
                }

                if (!consolidacionEnCurso) {
                    consolidacionEnCurso = true;
                    boolean cambio = NeveraUtils.consolidarDuplicados(snapshot, neveraRef);
                    if (cambio) {
                        return;
                    }
                    consolidacionEnCurso = false;
                }

                Map<String, List<IngredienteModel>> categoriesMap = new HashMap<>();
                int totalCount = 0;

                for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                    String pushId = itemSnapshot.getKey();
                    String nombre = itemSnapshot.child("nombre").getValue(String.class);
                    Object cantidad = itemSnapshot.child("cantidad").getValue();
                    String unidad = itemSnapshot.child("unidad").getValue(String.class);
                    String categoria = itemSnapshot.child("categoria").getValue(String.class);

                    if (nombre == null || nombre.trim().isEmpty()) {
                        continue;
                    }

                    if (NeveraUtils.esCategoriaGenerica(categoria)) {
                        categoria = NeveraUtils.clasificarCategoria(nombre);
                    } else {
                        categoria = NeveraUtils.categoriaValidaOClasificar(categoria, nombre);
                    }

                    IngredienteModel item = new IngredienteModel(pushId, NeveraUtils.capitalizar(nombre), cantidad, unidad, categoria);

                    List<IngredienteModel> list = categoriesMap.get(categoria);
                    if (list == null) {
                        list = new ArrayList<>();
                        categoriesMap.put(categoria, list);
                    }
                    list.add(item);
                    totalCount++;
                }

                if (totalCount == 0) {
                    if (layoutEmptyNevera != null) layoutEmptyNevera.setVisibility(View.VISIBLE);
                    if (containerIngredientes != null) {
                        containerIngredientes.removeAllViews();
                        containerIngredientes.setVisibility(View.GONE);
                    }
                    if (tvSubtitle != null) tvSubtitle.setText("0 ingredientes");
                    return;
                }

                if (layoutEmptyNevera != null) layoutEmptyNevera.setVisibility(View.GONE);
                if (containerIngredientes != null) {
                    containerIngredientes.removeAllViews();
                    containerIngredientes.setVisibility(View.VISIBLE);
                }

                if (tvSubtitle != null) {
                    tvSubtitle.setText(totalCount + " ingrediente" + (totalCount == 1 ? "" : "s"));
                }

                List<String> sortedCategories = new ArrayList<>(categoriesMap.keySet());
                Collections.sort(sortedCategories, (cat1, cat2) -> {
                    int idx1 = NeveraUtils.ORDEN_CATEGORIAS.indexOf(cat1);
                    int idx2 = NeveraUtils.ORDEN_CATEGORIAS.indexOf(cat2);
                    if (idx1 == -1) idx1 = 999;
                    if (idx2 == -1) idx2 = 999;
                    return Integer.compare(idx1, idx2);
                });

                LayoutInflater inflater = LayoutInflater.from(Nevera.this);

                for (String categoryName : sortedCategories) {
                    List<IngredienteModel> items = categoriesMap.get(categoryName);
                    if (items == null || items.isEmpty()) continue;

                    Collections.sort(items, (a, b) -> NeveraUtils.quitarTildes(a.nombre).compareToIgnoreCase(NeveraUtils.quitarTildes(b.nombre)));

                    View categoryView = inflater.inflate(R.layout.item_categoria_nevera, containerIngredientes, false);
                    TextView tvCatTitle = categoryView.findViewById(R.id.tv_category_title);
                    TextView tvCatBadge = categoryView.findViewById(R.id.tv_category_badge);

                    if (tvCatTitle != null) tvCatTitle.setText(categoryName);
                    if (tvCatBadge != null) tvCatBadge.setText(String.valueOf(items.size()));

                    containerIngredientes.addView(categoryView);

                    for (IngredienteModel item : items) {
                        View itemView = inflater.inflate(R.layout.item_ingrediente_nevera, containerIngredientes, false);

                        TextView tvName = itemView.findViewById(R.id.tv_ingredient_name);
                        TextView tvQuantity = itemView.findViewById(R.id.tv_ingredient_quantity);
                        ImageView ivIcon = itemView.findViewById(R.id.iv_ingredient_icon);
                        ImageButton btnEdit = itemView.findViewById(R.id.btn_edit_ingredient);
                        ImageButton btnDelete = itemView.findViewById(R.id.btn_delete_ingredient);

                        if (tvName != null) tvName.setText(item.nombre);

                        String cantStr = formatCantidad(item.cantidad);
                        String unitStr = item.unidad != null ? item.unidad : "";
                        String detailText = (cantStr + " " + unitStr).trim();
                        if (tvQuantity != null) tvQuantity.setText(detailText);

                        if (ivIcon != null) ivIcon.setImageResource(IconosAlimentos.iconoPara(Nevera.this, item.nombre));

                        if (btnEdit != null) {
                            btnEdit.setContentDescription("Editar " + item.nombre);
                            btnEdit.setOnClickListener(v -> mostrarDialogoEditar(item));
                        }

                        if (btnDelete != null) {
                            btnDelete.setContentDescription("Eliminar " + item.nombre);
                            btnDelete.setOnClickListener(v -> {
                                if (item.pushId != null && neveraRef != null) {
                                    Map<String, Object> restoreData = new HashMap<>();
                                    restoreData.put("nombre", item.nombre);
                                    restoreData.put("cantidad", item.cantidad);
                                    restoreData.put("unidad", item.unidad);
                                    restoreData.put("categoria", item.categoria);

                                    neveraRef.child(item.pushId).removeValue()
                                            .addOnSuccessListener(aVoid -> {
                                                Snackbar.make(findViewById(R.id.main), getString(R.string.snack_deleted), Snackbar.LENGTH_LONG)
                                                        .setAction(getString(R.string.btn_undo), undoView -> {
                                                            if (neveraRef != null && item.pushId != null) {
                                                                neveraRef.child(item.pushId).setValue(restoreData);
                                                            }
                                                        })
                                                        .show();
                                            })
                                            .addOnFailureListener(e -> Toast.makeText(Nevera.this, "Error al eliminar ingrediente", Toast.LENGTH_SHORT).show());
                                }
                            });
                        }

                        containerIngredientes.addView(itemView);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(Nevera.this, "Error al cargar la nevera: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        neveraRef.addValueEventListener(neveraEventListener);
    }

    private void mostrarDialogoEditar(IngredienteModel item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_editar_ingrediente, null);

        TextView tvTitle = dialogView.findViewById(R.id.tv_dialog_title);
        EditText etCantidad = dialogView.findViewById(R.id.et_cantidad);
        Spinner spinnerUnidad = dialogView.findViewById(R.id.spinner_unidad);

        if (tvTitle != null) {
            tvTitle.setText("Editar " + item.nombre);
        }

        if (etCantidad != null) {
            etCantidad.setText(formatCantidad(item.cantidad));
            etCantidad.setSelection(etCantidad.getText().length());
            etCantidad.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.hideSoftInputFromWindow(etCantidad.getWindowToken(), 0);
                    }
                    return true;
                }
                return false;
            });
        }

        String[] unidades = new String[]{"uds", "g", "ml", "L", "kg"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, unidades);
        if (spinnerUnidad != null) {
            spinnerUnidad.setAdapter(adapter);
            String currentUnit = item.unidad != null ? item.unidad.trim() : "uds";
            for (int i = 0; i < unidades.length; i++) {
                if (unidades[i].equalsIgnoreCase(currentUnit)) {
                    spinnerUnidad.setSelection(i);
                    break;
                }
            }
        }

        builder.setView(dialogView);
        builder.setPositiveButton("Guardar", (dialog, which) -> {
            String cantText = etCantidad != null ? etCantidad.getText().toString().trim() : "";
            if (cantText.isEmpty()) {
                Toast.makeText(this, "Ingresa una cantidad válida", Toast.LENGTH_SHORT).show();
                return;
            }

            Object nuevaCantidad;
            try {
                if (cantText.contains(".")) {
                    nuevaCantidad = Double.parseDouble(cantText);
                } else {
                    nuevaCantidad = Long.parseLong(cantText);
                }
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Cantidad no válida", Toast.LENGTH_SHORT).show();
                return;
            }

            String nuevaUnidad = spinnerUnidad != null ? spinnerUnidad.getSelectedItem().toString() : "uds";

            if (item.pushId != null && neveraRef != null) {
                neveraRef.child(item.pushId).child("cantidad").setValue(nuevaCantidad);
                neveraRef.child(item.pushId).child("unidad").setValue(nuevaUnidad)
                        .addOnSuccessListener(aVoid -> Toast.makeText(Nevera.this, item.nombre + " actualizado", Toast.LENGTH_SHORT).show())
                        .addOnFailureListener(e -> Toast.makeText(Nevera.this, "Error al actualizar ingrediente", Toast.LENGTH_SHORT).show());
            }
        });

        builder.setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private String formatCantidad(Object cantidad) {
        if (cantidad == null) return "1";
        if (cantidad instanceof Long) {
            return String.valueOf(cantidad);
        } else if (cantidad instanceof Double) {
            double d = (Double) cantidad;
            if (d == (long) d) {
                return String.valueOf((long) d);
            } else {
                return String.valueOf(d);
            }
        }
        return cantidad.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (neveraRef != null && neveraEventListener != null) {
            neveraRef.removeEventListener(neveraEventListener);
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
        });

        findViewById(R.id.btn_nav_recetas).setOnClickListener(v -> {
            Intent intent = new Intent(this, Recetas.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_perfil).setOnClickListener(v -> {
            Intent intent = new Intent(this, Perfil.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });
    }
}

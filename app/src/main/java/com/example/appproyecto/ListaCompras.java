package com.example.appproyecto;

import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class ListaCompras extends AppCompatActivity {

    private EditText etItemName, etItemQty;
    private MaterialButton btnAddShoppingItem, btnClearBought;
    private LinearLayout containerShoppingList, layoutEmptyShopping;

    private DatabaseReference shoppingRef;
    private ValueEventListener shoppingListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_lista_compras);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        cargarListaCompras();
    }

    private void initViews() {
        findViewById(R.id.btn_back_lista_compras).setOnClickListener(v -> finish());

        etItemName = findViewById(R.id.et_item_name);
        etItemQty = findViewById(R.id.et_item_qty);
        btnAddShoppingItem = findViewById(R.id.btn_add_shopping_item);
        btnClearBought = findViewById(R.id.btn_clear_bought);

        containerShoppingList = findViewById(R.id.container_shopping_list);
        layoutEmptyShopping = findViewById(R.id.layout_empty_shopping);

        if (btnAddShoppingItem != null) {
            btnAddShoppingItem.setOnClickListener(v -> agregarItemManual());
        }

        if (btnClearBought != null) {
            btnClearBought.setOnClickListener(v -> confirmarBorrarComprados());
        }
    }

    private void cargarListaCompras() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (layoutEmptyShopping != null) layoutEmptyShopping.setVisibility(View.VISIBLE);
            if (containerShoppingList != null) containerShoppingList.setVisibility(View.GONE);
            return;
        }

        String uid = user.getUid();
        shoppingRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("lista_compras");

        if (shoppingListener != null) {
            shoppingRef.removeEventListener(shoppingListener);
        }

        shoppingListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (containerShoppingList == null) return;
                containerShoppingList.removeAllViews();

                if (!snapshot.exists() || snapshot.getChildrenCount() == 0) {
                    if (layoutEmptyShopping != null) layoutEmptyShopping.setVisibility(View.VISIBLE);
                    containerShoppingList.setVisibility(View.GONE);
                    return;
                }

                if (layoutEmptyShopping != null) layoutEmptyShopping.setVisibility(View.GONE);
                containerShoppingList.setVisibility(View.VISIBLE);

                LayoutInflater inflater = LayoutInflater.from(ListaCompras.this);
                long totalCount = snapshot.getChildrenCount();
                int index = 0;

                for (DataSnapshot child : snapshot.getChildren()) {
                    index++;
                    String id = child.getKey();
                    String nombre = child.child("nombre").getValue(String.class);
                    String cantidad = child.child("cantidad").getValue(String.class);
                    String recetaOrigen = child.child("recetaOrigen").getValue(String.class);
                    Boolean compradoObj = child.child("comprado").getValue(Boolean.class);
                    boolean comprado = compradoObj != null && compradoObj;

                    if (nombre == null || nombre.trim().isEmpty()) continue;

                    View itemView = inflater.inflate(R.layout.item_lista_compras, containerShoppingList, false);
                    CheckBox cbBought = itemView.findViewById(R.id.cb_bought);
                    TextView tvName = itemView.findViewById(R.id.tv_item_name);
                    TextView tvSub = itemView.findViewById(R.id.tv_item_sub);
                    View btnDelete = itemView.findViewById(R.id.btn_delete_item);
                    View divider = itemView.findViewById(R.id.divider_shopping);
                    ImageView ivIcon = itemView.findViewById(R.id.iv_item_icon);

                    if (ivIcon != null) {
                        ivIcon.setImageResource(IconosAlimentos.iconoPara(ListaCompras.this, nombre));
                    }

                    if (tvName != null) {
                        tvName.setText(NeveraUtils.capitalizar(nombre));
                        if (comprado) {
                            tvName.setPaintFlags(tvName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                            tvName.setTextColor(getResources().getColor(R.color.text_grey, getTheme()));
                        } else {
                            tvName.setPaintFlags(tvName.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                            tvName.setTextColor(getResources().getColor(R.color.dark_grey, getTheme()));
                        }
                    }

                    if (tvSub != null) {
                        String subText = (cantidad != null && !cantidad.trim().isEmpty()) ? cantidad : "1 ud";
                        if (recetaOrigen != null && !recetaOrigen.trim().isEmpty()) {
                            subText += " · de " + recetaOrigen;
                        }
                        tvSub.setText(subText);
                    }

                    if (cbBought != null) {
                        cbBought.setOnCheckedChangeListener(null);
                        cbBought.setChecked(comprado);
                        cbBought.setOnCheckedChangeListener((buttonView, isChecked) -> {
                            shoppingRef.child(id).child("comprado").setValue(isChecked);
                            if (isChecked) {
                                ofrecerAgregarANevera(nombre, cantidad);
                            }
                        });
                    }

                    if (btnDelete != null) {
                        btnDelete.setContentDescription("Eliminar " + nombre);
                        final String finalId = id;
                        final String finalNombre = nombre;
                        final String finalCantidad = cantidad;
                        final String finalRecetaOrigen = recetaOrigen;
                        final boolean finalComprado = comprado;
                        btnDelete.setOnClickListener(v -> {
                            if (shoppingRef != null && finalId != null) {
                                Map<String, Object> restoreData = new HashMap<>();
                                restoreData.put("id", finalId);
                                restoreData.put("nombre", finalNombre);
                                restoreData.put("cantidad", finalCantidad);
                                restoreData.put("recetaOrigen", finalRecetaOrigen);
                                restoreData.put("comprado", finalComprado);

                                shoppingRef.child(finalId).removeValue().addOnSuccessListener(aVoid -> {
                                    Snackbar.make(findViewById(R.id.main), getString(R.string.snack_deleted), Snackbar.LENGTH_LONG)
                                            .setAction(getString(R.string.btn_undo), undoView -> {
                                                if (shoppingRef != null && finalId != null) {
                                                    shoppingRef.child(finalId).setValue(restoreData);
                                                }
                                            })
                                            .show();
                                });
                            }
                        });
                    }

                    if (divider != null) {
                        divider.setVisibility(index < totalCount ? View.VISIBLE : View.GONE);
                    }

                    containerShoppingList.addView(itemView);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        shoppingRef.addValueEventListener(shoppingListener);
    }

    private void ofrecerAgregarANevera(String nombre, String cantidadStr) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        double cantVal = 1.0;
        String unidadVal = "uds";
        if (cantidadStr != null && !cantidadStr.trim().isEmpty()) {
            String[] parts = cantidadStr.trim().split(" ");
            try {
                cantVal = Double.parseDouble(parts[0]);
            } catch (Exception ignored) {}
            if (parts.length > 1) {
                unidadVal = parts[1];
            }
        }

        final double finalCant = cantVal;
        final String finalUnidad = unidadVal;

        String msg = getString(R.string.dialog_add_to_fridge_msg, NeveraUtils.capitalizar(nombre));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_add_to_fridge_title)
                .setMessage(msg)
                .setPositiveButton(R.string.btn_add_to_fridge_confirm, (dialog, which) -> {
                    String uid = user.getUid();
                    DatabaseReference neveraRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera");
                    String cat = NeveraUtils.clasificarCategoria(nombre);
                    NeveraUtils.NuevoIngrediente item = new NeveraUtils.NuevoIngrediente(nombre, finalCant, finalUnidad, cat);

                    NeveraUtils.agregarIngredientes(neveraRef, Collections.singletonList(item), new NeveraUtils.Callback() {
                        @Override
                        public void onSuccess(int creados, int actualizados) {
                            String snackMsg = getString(R.string.snack_added_to_fridge, NeveraUtils.capitalizar(nombre));
                            Snackbar.make(findViewById(R.id.main), snackMsg, Snackbar.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(Exception e) {}
                    });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void agregarItemManual() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        String name = etItemName != null ? etItemName.getText().toString().trim() : "";
        if (TextUtils.isEmpty(name)) {
            Snackbar.make(findViewById(R.id.main), "Ingresa el nombre del ingrediente", Snackbar.LENGTH_SHORT).show();
            return;
        }

        String qty = etItemQty != null ? etItemQty.getText().toString().trim() : "";
        if (qty.isEmpty()) qty = "1 ud";

        String uid = user.getUid();
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("lista_compras");

        String key = NeveraUtils.normalizarClave(name).replace(" ", "_");
        if (key.isEmpty()) key = "item_" + System.currentTimeMillis();

        Map<String, Object> itemData = new HashMap<>();
        itemData.put("id", key);
        itemData.put("nombre", name);
        itemData.put("cantidad", qty);
        itemData.put("recetaOrigen", "Manual");
        itemData.put("comprado", false);
        itemData.put("fecha", System.currentTimeMillis());

        ref.child(key).setValue(itemData).addOnSuccessListener(aVoid -> {
            if (etItemName != null) etItemName.setText("");
            if (etItemQty != null) etItemQty.setText("");
            Snackbar.make(findViewById(R.id.main), getString(R.string.snack_shopping_item_added), Snackbar.LENGTH_SHORT).show();
        });
    }

    private void confirmarBorrarComprados() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_clear_bought_title)
                .setMessage(R.string.dialog_clear_bought_msg)
                .setPositiveButton(R.string.btn_delete, (dialog, which) -> {
                    String uid = user.getUid();
                    DatabaseReference ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("lista_compras");
                    ref.addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            if (!snapshot.exists()) return;
                            for (DataSnapshot child : snapshot.getChildren()) {
                                Boolean compradoObj = child.child("comprado").getValue(Boolean.class);
                                if (compradoObj != null && compradoObj) {
                                    child.getRef().removeValue();
                                }
                            }
                            Snackbar.make(findViewById(R.id.main), "Elementos comprados borrados", Snackbar.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {}
                    });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (shoppingRef != null && shoppingListener != null) {
            shoppingRef.removeEventListener(shoppingListener);
        }
    }
}

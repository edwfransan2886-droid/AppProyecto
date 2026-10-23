package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class Inicio extends AppCompatActivity {

    private TextView tvDate, tvGreeting;
    private TextView tvStatIngredients, tvStatRecipes, tvStatPlanned;
    private TextView tvEmptyRecent, tvViewAllRecent;
    private GridLayout gridRecentIngredients;

    private DatabaseReference userRef, neveraRef, recetasIaRef, planesRef;
    private ValueEventListener userListener, neveraListener, recetasIaListener, planesListener;
    private DataSnapshot neveraSnapshot, recetasIaSnapshot, planesSnapshot;

    public static class RecentItem {
        public String nombre;
        public Object cantidad;
        public String unidad;

        public RecentItem(String nombre, Object cantidad, String unidad) {
            this.nombre = nombre;
            this.cantidad = cantidad;
            this.unidad = unidad;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inicio);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupDate();
        setupActions();
        setupBottomNav();
        setupBackNavigation();
        cargarDatosFirebase();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishAffinity();
            }
        });
    }

    private void initViews() {
        tvDate = findViewById(R.id.tv_date);
        tvGreeting = findViewById(R.id.tv_greeting);
        tvStatIngredients = findViewById(R.id.tv_stat_ingredients);
        tvStatRecipes = findViewById(R.id.tv_stat_recipes);
        tvStatPlanned = findViewById(R.id.tv_stat_planned);
        tvEmptyRecent = findViewById(R.id.tv_empty_recent);
        tvViewAllRecent = findViewById(R.id.tv_view_all_recent);
        gridRecentIngredients = findViewById(R.id.grid_recent_ingredients);

        if (tvViewAllRecent != null) {
            tvViewAllRecent.setOnClickListener(v -> {
                Intent intent = new Intent(this, Nevera.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
                overridePendingTransition(0, 0);
            });
        }

        if (tvStatPlanned != null) {
            tvStatPlanned.setOnClickListener(v -> startActivity(new Intent(this, Plan_semanal.class)));
            View parent = (View) tvStatPlanned.getParent();
            if (parent != null) {
                parent.setOnClickListener(v -> startActivity(new Intent(this, Plan_semanal.class)));
            }
        }
    }

    private void setupDate() {
        if (tvDate != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("EEEE, d MMMM", new Locale("es", "ES"));
            String currentDate = sdf.format(new Date());
            currentDate = currentDate.substring(0, 1).toUpperCase() + currentDate.substring(1);
            tvDate.setText(currentDate);
        }
    }

    private void cargarDatosFirebase() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (tvGreeting != null) tvGreeting.setText(getString(R.string.greeting_hola, ""));
            if (tvStatIngredients != null) tvStatIngredients.setText("0");
            if (tvStatRecipes != null) tvStatRecipes.setText("0");
            if (tvStatPlanned != null) tvStatPlanned.setText("0");
            if (tvEmptyRecent != null) tvEmptyRecent.setVisibility(View.VISIBLE);
            if (gridRecentIngredients != null) gridRecentIngredients.setVisibility(View.GONE);
            return;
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
                    nombre = user.getEmail() != null ? user.getEmail().split("@")[0] : "";
                }
                if (tvGreeting != null) {
                    tvGreeting.setText(getString(R.string.greeting_hola, nombre));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        userRef.addValueEventListener(userListener);

        // 2. Nevera Count & Recent Ingredients
        neveraRef = rootRef.child("nevera");
        neveraListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                neveraSnapshot = snapshot;
                actualizarContadores();

                long totalCount = snapshot.exists() ? snapshot.getChildrenCount() : 0;

                if (!snapshot.exists() || totalCount == 0) {
                    if (tvEmptyRecent != null) tvEmptyRecent.setVisibility(View.VISIBLE);
                    if (gridRecentIngredients != null) {
                        gridRecentIngredients.removeAllViews();
                        gridRecentIngredients.setVisibility(View.GONE);
                    }
                    return;
                }

                List<RecentItem> itemsList = new ArrayList<>();
                for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                    String nombre = itemSnapshot.child("nombre").getValue(String.class);
                    Object cantidad = itemSnapshot.child("cantidad").getValue();
                    String unidad = itemSnapshot.child("unidad").getValue(String.class);

                    if (nombre != null && !nombre.trim().isEmpty()) {
                        itemsList.add(new RecentItem(nombre, cantidad, unidad));
                    }
                }

                if (itemsList.isEmpty()) {
                    if (tvEmptyRecent != null) tvEmptyRecent.setVisibility(View.VISIBLE);
                    if (gridRecentIngredients != null) {
                        gridRecentIngredients.removeAllViews();
                        gridRecentIngredients.setVisibility(View.GONE);
                    }
                    return;
                }

                Collections.reverse(itemsList); // Most recent first
                int limit = Math.min(itemsList.size(), 6);
                List<RecentItem> recentItems = itemsList.subList(0, limit);

                if (tvEmptyRecent != null) tvEmptyRecent.setVisibility(View.GONE);
                if (gridRecentIngredients != null) {
                    gridRecentIngredients.removeAllViews();
                    gridRecentIngredients.setVisibility(View.VISIBLE);

                    LayoutInflater inflater = LayoutInflater.from(Inicio.this);
                    for (RecentItem item : recentItems) {
                        View itemView = inflater.inflate(R.layout.item_ingrediente_reciente, gridRecentIngredients, false);
                        TextView tvName = itemView.findViewById(R.id.tv_recent_name);
                        TextView tvQuantity = itemView.findViewById(R.id.tv_recent_quantity);
                        ImageView ivIcon = itemView.findViewById(R.id.iv_recent_icon);

                        if (tvName != null) tvName.setText(item.nombre);
                        String cantStr = formatCantidad(item.cantidad);
                        String unitStr = item.unidad != null ? item.unidad : "";
                        if (tvQuantity != null) tvQuantity.setText((cantStr + " " + unitStr).trim());
                        if (ivIcon != null) ivIcon.setImageResource(IconosAlimentos.iconoPara(Inicio.this, item.nombre));

                        gridRecentIngredients.addView(itemView);
                    }
                }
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

        // 4. Planned Meals Count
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
    }

    private void actualizarContadores() {
        int ingCount = ContadoresUtils.contarIngredientes(neveraSnapshot);
        int recCount = ContadoresUtils.contarRecetas(neveraSnapshot, recetasIaSnapshot);
        int planCount = ContadoresUtils.contarPlanes(planesSnapshot);

        if (tvStatIngredients != null) tvStatIngredients.setText(String.valueOf(ingCount));
        if (tvStatRecipes != null) tvStatRecipes.setText(String.valueOf(recCount));
        if (tvStatPlanned != null) tvStatPlanned.setText(String.valueOf(planCount));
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

    private void setupActions() {
        findViewById(R.id.btn_scan).setOnClickListener(v -> {
            startActivity(new Intent(this, EscanerIa.class));
        });

        findViewById(R.id.btn_add_manually).setOnClickListener(v -> {
            startActivity(new Intent(this, agregar_manualmente.class));
        });
    }

    private void setupBottomNav() {
        findViewById(R.id.btn_nav_inicio).setOnClickListener(v -> {
            // Already here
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
            Intent intent = new Intent(this, Perfil.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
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
    }
}
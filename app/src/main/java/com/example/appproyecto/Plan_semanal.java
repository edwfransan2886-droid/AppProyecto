package com.example.appproyecto;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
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
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import kotlin.Unit;

public class Plan_semanal extends AppCompatActivity {

    private LinearLayout containerPlanes;
    private TextView tvEmptyPlanes;
    private View layoutSummary;
    private TextView tvSummaryMeals, tvSummaryRecipes, tvSummaryUnplanned;
    private DatabaseReference planesRef;
    private ValueEventListener planesListener;

    private int selectedDia = 1; // 1 = Lunes ... 7 = Domingo
    private final List<DataSnapshot> cachedPlans = new ArrayList<>();
    private GestureDetector gestureDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_plan_semanal);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        selectedDia = obtenerDiaHoy();

        initViews();
        setupDaySelectorClicks();
        setupGestureDetector();
        setupBottomNav();
        cargarPlanesFirebase();
    }

    private void initViews() {
        containerPlanes = findViewById(R.id.container_planes);
        tvEmptyPlanes = findViewById(R.id.tv_empty_planes);
        layoutSummary = findViewById(R.id.layout_summary);
        tvSummaryMeals = findViewById(R.id.tv_summary_meals);
        tvSummaryRecipes = findViewById(R.id.tv_summary_recipes);
        tvSummaryUnplanned = findViewById(R.id.tv_summary_unplanned);
        mostrarFechasDeLaSemana();
    }

    /** Escribe el número de cada día (Lun 16, Mar 17…) y el rango de la semana actual. */
    private void mostrarFechasDeLaSemana() {
        Locale es = Locale.forLanguageTag("es");
        Calendar lunes = Calendar.getInstance();
        lunes.add(Calendar.DAY_OF_MONTH, -(obtenerDiaHoy() - 1));
        Calendar domingo = (Calendar) lunes.clone();
        domingo.add(Calendar.DAY_OF_MONTH, 6);

        int[] numIds = {R.id.tv_num_1, R.id.tv_num_2, R.id.tv_num_3, R.id.tv_num_4, R.id.tv_num_5, R.id.tv_num_6, R.id.tv_num_7};
        Calendar dia = (Calendar) lunes.clone();
        for (int id : numIds) {
            TextView tv = findViewById(id);
            if (tv != null) tv.setText(String.valueOf(dia.get(Calendar.DAY_OF_MONTH)));
            dia.add(Calendar.DAY_OF_MONTH, 1);
        }

        TextView tvRango = findViewById(R.id.tv_rango_semana);
        if (tvRango != null) {
            SimpleDateFormat mes = new SimpleDateFormat("MMMM", es);
            String rango;
            if (lunes.get(Calendar.MONTH) == domingo.get(Calendar.MONTH)) {
                rango = lunes.get(Calendar.DAY_OF_MONTH) + " – " + domingo.get(Calendar.DAY_OF_MONTH)
                        + " de " + mes.format(domingo.getTime());
            } else {
                rango = lunes.get(Calendar.DAY_OF_MONTH) + " de " + mes.format(lunes.getTime()) + " – "
                        + domingo.get(Calendar.DAY_OF_MONTH) + " de " + mes.format(domingo.getTime());
            }
            tvRango.setText(rango);
        }
    }

    private void setupDaySelectorClicks() {
        for (int i = 1; i <= 7; i++) {
            final int dia = i;
            int dayLayoutId;
            switch (i) {
                case 1: dayLayoutId = R.id.day_1; break;
                case 2: dayLayoutId = R.id.day_2; break;
                case 3: dayLayoutId = R.id.day_3; break;
                case 4: dayLayoutId = R.id.day_4; break;
                case 5: dayLayoutId = R.id.day_5; break;
                case 6: dayLayoutId = R.id.day_6; break;
                default: dayLayoutId = R.id.day_7; break;
            }
            View dayView = findViewById(dayLayoutId);
            if (dayView != null) {
                dayView.setOnClickListener(v -> seleccionarDia(dia));
            }
        }
    }

    private void setupGestureDetector() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 70;
            private static final int SWIPE_VELOCITY_THRESHOLD = 70;

            @Override
            public boolean onFling(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();
                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        if (diffX > 0) {
                            cambiarDia(-1);
                        } else {
                            cambiarDia(1);
                        }
                        return true;
                    }
                }
                return false;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void cambiarDia(int delta) {
        int nuevoDia = selectedDia + delta;
        if (nuevoDia > 7) nuevoDia = 1;
        if (nuevoDia < 1) nuevoDia = 7;
        seleccionarDia(nuevoDia);
    }

    private void seleccionarDia(int dia) {
        selectedDia = dia;
        actualizarUISelectorDias();
        if (containerPlanes != null) {
            containerPlanes.animate().alpha(0.2f).setDuration(100).withEndAction(() -> {
                renderizarPlanesDelDia();
                containerPlanes.animate().alpha(1f).setDuration(150).start();
            }).start();
        } else {
            renderizarPlanesDelDia();
        }
    }

    private void actualizarUISelectorDias() {
        Set<Integer> diasConRecetas = new HashSet<>();
        for (DataSnapshot snap : cachedPlans) {
            Long d = snap.child("dia").getValue(Long.class);
            if (d != null) {
                diasConRecetas.add(d.intValue());
            }
        }

        int verde = ContextCompat.getColor(this, R.color.primary_green);
        int blanco = ContextCompat.getColor(this, R.color.white);
        int[] dayIds = {R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6, R.id.day_7};
        int[] tvIds = {R.id.tv_day_1, R.id.tv_day_2, R.id.tv_day_3, R.id.tv_day_4, R.id.tv_day_5, R.id.tv_day_6, R.id.tv_day_7};
        int[] numIds = {R.id.tv_num_1, R.id.tv_num_2, R.id.tv_num_3, R.id.tv_num_4, R.id.tv_num_5, R.id.tv_num_6, R.id.tv_num_7};
        int[] dotIds = {R.id.dot_1, R.id.dot_2, R.id.dot_3, R.id.dot_4, R.id.dot_5, R.id.dot_6, R.id.dot_7};

        for (int i = 1; i <= 7; i++) {
            View dayView = findViewById(dayIds[i - 1]);
            TextView tvDay = findViewById(tvIds[i - 1]);
            TextView tvNum = findViewById(numIds[i - 1]);
            View dotView = findViewById(dotIds[i - 1]);

            boolean isSelected = (i == selectedDia);
            int colorTexto = isSelected ? verde : blanco;

            if (dayView != null) {
                dayView.setBackgroundResource(isSelected ? R.drawable.day_selected_bg : R.drawable.dia_pill_normal);
            }
            if (tvDay != null) {
                tvDay.setTextColor(colorTexto);
                tvDay.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
            }
            if (tvNum != null) {
                tvNum.setTextColor(colorTexto);
            }
            if (dotView != null) {
                dotView.setBackgroundResource(isSelected ? R.drawable.day_indicator_dot : R.drawable.punto_dia_blanco);
                dotView.setVisibility(diasConRecetas.contains(i) ? View.VISIBLE : View.INVISIBLE);
            }
        }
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

    private int obtenerDiaDesdeTimestamp(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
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

    private void cargarPlanesFirebase() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (containerPlanes != null) containerPlanes.removeAllViews();
            if (tvEmptyPlanes != null) tvEmptyPlanes.setVisibility(View.VISIBLE);
            if (layoutSummary != null) layoutSummary.setVisibility(View.GONE);
            updateSummary(0, 0, 7);
            return;
        }

        String uid = user.getUid();
        planesRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("planes");

        if (planesListener != null) {
            planesRef.removeEventListener(planesListener);
        }

        planesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (planesRef == null) return;

                Map<String, Object> updateMap = new HashMap<>();
                boolean needsMigration = false;

                for (DataSnapshot itemSnap : snapshot.getChildren()) {
                    String key = itemSnap.getKey();
                    if (key == null) continue;

                    Long diaObj = itemSnap.child("dia").getValue(Long.class);
                    Long fecha = itemSnap.child("fecha").getValue(Long.class);
                    String recipeId = itemSnap.child("id").getValue(String.class);
                    if (recipeId == null) recipeId = key;

                    int dia = diaObj != null ? diaObj.intValue() : (fecha != null ? obtenerDiaDesdeTimestamp(fecha) : obtenerDiaHoy());
                    if (dia < 1 || dia > 7) dia = 1;

                    String expectedKey = dia + "_" + recipeId;
                    if (diaObj == null || !key.equals(expectedKey)) {
                        needsMigration = true;
                        Map<String, Object> data = new HashMap<>();
                        for (DataSnapshot child : itemSnap.getChildren()) {
                            data.put(child.getKey(), child.getValue());
                        }
                        data.put("dia", dia);
                        if (!data.containsKey("fecha")) {
                            data.put("fecha", System.currentTimeMillis());
                        }
                        if (!data.containsKey("id")) {
                            data.put("id", recipeId);
                        }
                        updateMap.put(expectedKey, data);
                        updateMap.put(key, null);
                    }
                }

                if (needsMigration && !updateMap.isEmpty()) {
                    planesRef.updateChildren(updateMap);
                    return;
                }

                cachedPlans.clear();
                if (snapshot.exists()) {
                    for (DataSnapshot itemSnap : snapshot.getChildren()) {
                        cachedPlans.add(itemSnap);
                    }
                }

                actualizarUISelectorDias();
                renderizarPlanesDelDia();
                calcularResumenSemanal();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(Plan_semanal.this, "Error al cargar planes: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        planesRef.addValueEventListener(planesListener);
    }

    private void renderizarPlanesDelDia() {
        if (containerPlanes == null) return;
        containerPlanes.removeAllViews();

        List<DataSnapshot> planesDelDia = new ArrayList<>();
        for (DataSnapshot snap : cachedPlans) {
            Long d = snap.child("dia").getValue(Long.class);
            if (d != null && d.intValue() == selectedDia) {
                planesDelDia.add(snap);
            }
        }

        if (planesDelDia.isEmpty()) {
            if (tvEmptyPlanes != null) {
                tvEmptyPlanes.setText("No tienes recetas para el " + getNombreDia(selectedDia) + ". Agrega una desde el detalle de una receta.");
                tvEmptyPlanes.setVisibility(View.VISIBLE);
            }
            return;
        }

        if (tvEmptyPlanes != null) {
            tvEmptyPlanes.setVisibility(View.GONE);
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        SimpleDateFormat sdf = new SimpleDateFormat("d MMM", Locale.forLanguageTag("es"));

        for (DataSnapshot itemSnap : planesDelDia) {
            String key = itemSnap.getKey();
            if (key == null) continue;
            String nombre = itemSnap.child("nombre").getValue(String.class);
            Long fecha = itemSnap.child("fecha").getValue(Long.class);
            String recipeId = itemSnap.child("id").getValue(String.class);
            String recipeJson = itemSnap.child("recipeJson").getValue(String.class);

            if (nombre == null || nombre.trim().isEmpty()) {
                nombre = "Receta planificada";
            }

            View rowView = inflater.inflate(R.layout.item_plan_row, containerPlanes, false);
            ImageView ivImage = rowView.findViewById(R.id.iv_plan_image);
            TextView tvTitle = rowView.findViewById(R.id.tv_plan_title);
            TextView tvDate = rowView.findViewById(R.id.tv_plan_date);
            ImageButton btnDelete = rowView.findViewById(R.id.btn_delete_plan);

            if (tvTitle != null) tvTitle.setText(nombre);
            if (tvDate != null) {
                String dateStr = fecha != null ? "Agregada el " + sdf.format(new Date(fecha)).replace(".", "") : "";
                tvDate.setText(dateStr);
            }

            if (ivImage != null) {
                RecipeModel catalogRecipe = recipeId != null ? RecipeCatalog.getRecipeById(recipeId) : null;
                int placeholderRes = catalogRecipe != null && catalogRecipe.imagenResId != 0
                        ? catalogRecipe.imagenResId
                        : ImagenRecetaRepository.INSTANCE.getPlaceholderDrawableRes(nombre);
                ivImage.setImageResource(placeholderRes);

                final String safeKey = key;
                ivImage.setTag(safeKey);
                String q = catalogRecipe != null ? catalogRecipe.q : "";
                String q2 = catalogRecipe != null ? catalogRecipe.q2 : "";
                String q3 = catalogRecipe != null ? catalogRecipe.q3 : "";

                ImagenRecetaRepository.INSTANCE.obtenerImagen(Plan_semanal.this, recipeId != null ? recipeId : safeKey, q, q2, q3, nombre, bitmap -> {
                    if (bitmap != null && safeKey.equals(ivImage.getTag())) {
                        ivImage.setAlpha(0f);
                        ivImage.setImageBitmap(bitmap);
                        ivImage.animate().alpha(1f).setDuration(200).start();
                    }
                    return Unit.INSTANCE;
                });
            }

            final String finalRecipeId = recipeId;
            final String finalRecipeJson = recipeJson;
            rowView.setOnClickListener(v -> {
                Intent intent = new Intent(Plan_semanal.this, Detalle_receta.class);
                if (finalRecipeJson != null && !finalRecipeJson.trim().isEmpty()) {
                    intent.putExtra("RECIPE_JSON", finalRecipeJson);
                } else if (finalRecipeId != null) {
                    intent.putExtra("RECIPE_ID", finalRecipeId);
                }
                startActivity(intent);
            });

            ImageButton btnMoreOptions = rowView.findViewById(R.id.btn_more_options);
            if (btnMoreOptions != null) {
                btnMoreOptions.setOnClickListener(v -> {
                    PopupMenu popup = new PopupMenu(Plan_semanal.this, btnMoreOptions);
                    popup.getMenu().add("Mover a otro día");
                    popup.getMenu().add("Quitar del plan");
                    popup.setOnMenuItemClickListener(menuItem -> {
                        if (menuItem.getTitle() != null && "Mover a otro día".contentEquals(menuItem.getTitle())) {
                            String[] diasNombres = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
                            new AlertDialog.Builder(Plan_semanal.this)
                                    .setTitle("Mover receta a otro día")
                                    .setItems(diasNombres, (dialog, which) -> {
                                        int nuevoDia = which + 1;
                                        if (nuevoDia == selectedDia) {
                                            Toast.makeText(Plan_semanal.this, "La receta ya está en este día", Toast.LENGTH_SHORT).show();
                                            return;
                                        }
                                        moverRecetaADia(itemSnap, nuevoDia);
                                    })
                                    .show();
                        } else if (menuItem.getTitle() != null && "Quitar del plan".contentEquals(menuItem.getTitle())) {
                            if (btnDelete != null) btnDelete.performClick();
                        }
                        return true;
                    });
                    popup.show();
                });
            }

            rowView.setOnLongClickListener(v -> {
                String[] diasNombres = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
                new AlertDialog.Builder(Plan_semanal.this)
                        .setTitle("Mover receta a otro día")
                        .setItems(diasNombres, (dialog, which) -> {
                            int nuevoDia = which + 1;
                            if (nuevoDia == selectedDia) {
                                Toast.makeText(Plan_semanal.this, "La receta ya está en este día", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            moverRecetaADia(itemSnap, nuevoDia);
                        })
                        .show();
                return true;
            });

            if (btnDelete != null) {
                final String finalNombre = nombre;
                final String finalKey = key;
                btnDelete.setContentDescription("Quitar " + finalNombre);
                btnDelete.setOnClickListener(v -> new AlertDialog.Builder(Plan_semanal.this)
                        .setTitle("Quitar del plan")
                        .setMessage("¿Estás seguro de quitar \"" + finalNombre + "\" de tu plan del " + getNombreDia(selectedDia) + "?")
                        .setPositiveButton("Quitar", (dialog, which) -> {
                            if (planesRef != null) {
                                planesRef.child(finalKey).removeValue()
                                        .addOnSuccessListener(aVoid -> Toast.makeText(Plan_semanal.this, finalNombre + " eliminado del plan", Toast.LENGTH_SHORT).show())
                                        .addOnFailureListener(e -> Toast.makeText(Plan_semanal.this, "Error al eliminar del plan", Toast.LENGTH_SHORT).show());
                            }
                        })
                        .setNegativeButton("Cancelar", null)
                        .show());
            }

            containerPlanes.addView(rowView);
        }
    }

    private void moverRecetaADia(DataSnapshot itemSnap, int nuevoDia) {
        String recipeId = itemSnap.child("id").getValue(String.class);
        if (recipeId == null) recipeId = itemSnap.getKey();
        String nuevaClave = nuevoDia + "_" + recipeId;

        if (planesRef == null) return;

        planesRef.child(nuevaClave).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Toast.makeText(Plan_semanal.this, "Esta receta ya está en tu plan del " + getNombreDia(nuevoDia), Toast.LENGTH_SHORT).show();
                } else {
                    Map<String, Object> data = new HashMap<>();
                    for (DataSnapshot child : itemSnap.getChildren()) {
                        data.put(child.getKey(), child.getValue());
                    }
                    data.put("dia", nuevoDia);

                    Map<String, Object> updateMap = new HashMap<>();
                    updateMap.put(nuevaClave, data);
                    updateMap.put(itemSnap.getKey(), null);

                    planesRef.updateChildren(updateMap)
                            .addOnSuccessListener(aVoid -> Toast.makeText(Plan_semanal.this, "Receta movida a " + getNombreDia(nuevoDia), Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(e -> Toast.makeText(Plan_semanal.this, "Error al mover receta", Toast.LENGTH_SHORT).show());
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void calcularResumenSemanal() {
        int totalMeals = cachedPlans.size();
        Set<String> uniqueRecipes = new HashSet<>();
        Set<Integer> daysWithRecipes = new HashSet<>();

        for (DataSnapshot snap : cachedPlans) {
            String recipeId = snap.child("id").getValue(String.class);
            if (recipeId != null) uniqueRecipes.add(recipeId);
            Long d = snap.child("dia").getValue(Long.class);
            if (d != null) daysWithRecipes.add(d.intValue());
        }

        int daysWithoutRecipes = 7 - daysWithRecipes.size();
        updateSummary(totalMeals, uniqueRecipes.size(), daysWithoutRecipes);
    }

    private void updateSummary(int meals, int recipes, int unplannedDays) {
        if (tvSummaryMeals != null) tvSummaryMeals.setText(String.valueOf(meals));
        if (tvSummaryRecipes != null) tvSummaryRecipes.setText(String.valueOf(recipes));
        if (tvSummaryUnplanned != null) tvSummaryUnplanned.setText(String.valueOf(unplannedDays));
    }

    private void setupBottomNav() {
        View btnInicio = findViewById(R.id.btn_nav_inicio);
        View btnNevera = findViewById(R.id.btn_nav_nevera);
        View btnRecetas = findViewById(R.id.btn_nav_recetas);
        View btnPerfil = findViewById(R.id.btn_nav_perfil);

        if (btnInicio != null) {
            btnInicio.setOnClickListener(v -> {
                startActivity(new Intent(this, Inicio.class));
                overridePendingTransition(0, 0);
            });
        }
        if (btnNevera != null) {
            btnNevera.setOnClickListener(v -> {
                startActivity(new Intent(this, Nevera.class));
                overridePendingTransition(0, 0);
            });
        }
        if (btnRecetas != null) {
            btnRecetas.setOnClickListener(v -> {
                startActivity(new Intent(this, Recetas.class));
                overridePendingTransition(0, 0);
            });
        }
        if (btnPerfil != null) {
            btnPerfil.setOnClickListener(v -> {
                startActivity(new Intent(this, Perfil.class));
                overridePendingTransition(0, 0);
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (planesRef != null && planesListener != null) {
            planesRef.removeEventListener(planesListener);
        }
    }
}

package ph.edu.cnsc.dormmatejava;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class SettingsActivity extends AppCompatActivity {

    private PieChart pieChart;
    private BarChart barChart;
    private ListenerRegistration expensesListener;
    private String houseCode;
    private boolean isAdmin = false;
    private String currentUid;
    private String currentDisplayName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        NavigationHelper.setupBottomNavigation(this, R.id.nav_settings);

        TextView tvName = findViewById(R.id.tv_profile_name);
        TextView tvEmail = findViewById(R.id.tv_profile_email);
        pieChart = findViewById(R.id.pieChartCategory);
        barChart = findViewById(R.id.barChartUsers);

        setupCharts();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            tvEmail.setText(user.getEmail());
            FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                    .addOnSuccessListener(doc -> {
                        currentDisplayName = doc.getString("displayName");
                        currentUid = user.getUid();
                        tvName.setText(currentDisplayName);
                        houseCode = doc.getString("houseCode");
                        if (houseCode != null && !houseCode.isEmpty()) {
                            loadAnalytics();
                            
                            // Check if current user is the admin/creator of the house
                            FirebaseFirestore.getInstance().collection("houses").document(houseCode).get()
                                    .addOnSuccessListener(houseDoc -> {
                                        if (houseDoc.exists()) {
                                            String adminUid = houseDoc.getString("adminUid");
                                            isAdmin = user.getUid().equals(adminUid);
                                        }
                                    });
                        }
                    });
        }

        findViewById(R.id.btn_analytics_settle_up).setOnClickListener(v -> {
            Intent intent = new Intent(this, DashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            Toast.makeText(this, "Select a roommate from the debt summary to Settle Up!", Toast.LENGTH_LONG).show();
        });

        findViewById(R.id.btn_analytics_request_pay).setOnClickListener(v -> {
            Toast.makeText(this, "Payment reminder notifications sent to roommates!", Toast.LENGTH_SHORT).show();
            if (houseCode != null && !houseCode.isEmpty()) {
                FirestoreManager.getInstance().logActivity(houseCode, (currentDisplayName != null ? currentDisplayName : "A roommate") + " sent a house-wide payment reminder.");
            }
        });
    }

    private void setupCharts() {
        pieChart.getDescription().setEnabled(false);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleColor(Color.TRANSPARENT);
        pieChart.setEntryLabelColor(Color.BLACK);
        pieChart.setExtraOffsets(20f, 0f, 20f, 0f);
        pieChart.getLegend().setEnabled(true);

        barChart.getDescription().setEnabled(false);
        barChart.getAxisRight().setEnabled(false);
        barChart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        barChart.getXAxis().setDrawGridLines(false);
        barChart.getAxisLeft().setAxisMinimum(0f);
    }

    private void loadAnalytics() {
        if (expensesListener != null) expensesListener.remove();
        expensesListener = FirebaseFirestore.getInstance().collection("expenses")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;
                    if (value != null) {
                        Map<String, Float> categoryTotals = new HashMap<>();
                        Map<String, Float> userTotals = new HashMap<>();

                        for (QueryDocumentSnapshot doc : value) {
                            String category = doc.getString("category");
                            if (category == null || category.isEmpty()) category = "Others";
                            String addedBy = doc.getString("addedBy");
                            if (addedBy == null) addedBy = "Unknown";
                            String addedByUid = doc.getString("addedByUid");
                            
                            Double amountObj = doc.getDouble("amount");
                            float amount = amountObj != null ? amountObj.floatValue() : 0f;

                            categoryTotals.put(category, categoryTotals.getOrDefault(category, 0f) + amount);

                            userTotals.put(addedBy, userTotals.getOrDefault(addedBy, 0f) + amount);
                        }

                        updatePieChart(categoryTotals);
                        updateBarChart(userTotals);
                    }
                });
    }

    private void updatePieChart(Map<String, Float> totals) {
        ArrayList<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Float> entry : totals.entrySet()) {
            if (entry.getValue() > 0) {
                entries.add(new PieEntry(entry.getValue(), entry.getKey()));
            }
        }
        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextSize(12f);
        dataSet.setValueTextColor(Color.BLACK);
        
        // Move labels outside with connector lines
        dataSet.setXValuePosition(PieDataSet.ValuePosition.OUTSIDE_SLICE);
        dataSet.setYValuePosition(PieDataSet.ValuePosition.OUTSIDE_SLICE);
        dataSet.setValueLinePart1Length(0.4f);
        dataSet.setValueLinePart2Length(0.2f);
        dataSet.setValueLineColor(Color.DKGRAY);
        
        pieChart.setData(new PieData(dataSet));
        pieChart.invalidate();
    }

    private void updateBarChart(Map<String, Float> totals) {
        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, Float> entry : totals.entrySet()) {
            if (entry.getValue() > 0) {
                entries.add(new BarEntry(i, entry.getValue()));
                labels.add(entry.getKey());
                i++;
            }
        }
        
        BarDataSet dataSet = new BarDataSet(entries, "Spending (₱)");
        dataSet.setColors(ColorTemplate.PASTEL_COLORS);
        dataSet.setValueTextSize(12f);
        
        barChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        barChart.getXAxis().setLabelCount(labels.size());
        
        barChart.setData(new BarData(dataSet));
        barChart.invalidate();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.profile_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            showSettingsDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSettingsDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_settings, null);
        builder.setView(view);
        AlertDialog dialog = builder.create();

        MaterialButton btnLogout = view.findViewById(R.id.btn_logout);
        MaterialButton btnLeaveHouse = view.findViewById(R.id.btn_leave_house);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, AuthActivity.class));
            finishAffinity();
        });

        if (isAdmin) {
            btnLeaveHouse.setText("Delete House");
            btnLeaveHouse.setBackgroundColor(Color.RED);
            btnLeaveHouse.setTextColor(Color.WHITE);
            btnLeaveHouse.setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Delete House")
                        .setMessage("Are you sure you want to delete this house? This will remove all roommates from the house and delete all shared data.")
                        .setPositiveButton("Delete", (dialogInterface, i) -> {
                            deleteHouseData(dialog);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        } else {
            btnLeaveHouse.setOnClickListener(v -> {
                String uid = FirebaseAuth.getInstance().getUid();
                if (uid != null) {
                    FirebaseFirestore.getInstance().collection("users").document(uid)
                            .update("houseCode", "")
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Left House", Toast.LENGTH_SHORT).show();
                                startActivity(new Intent(this, AuthActivity.class));
                                finishAffinity();
                            });
                }
            });
        }

        dialog.show();
    }

    private void deleteHouseData(AlertDialog settingsDialog) {
        if (houseCode == null || houseCode.isEmpty()) return;

        FirebaseFirestore.getInstance().collection("users")
                .whereEqualTo("houseCode", houseCode)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    com.google.firebase.firestore.WriteBatch batch = FirebaseFirestore.getInstance().batch();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        batch.update(doc.getReference(), "houseCode", "");
                    }

                    com.google.firebase.firestore.DocumentReference houseRef = 
                            FirebaseFirestore.getInstance().collection("houses").document(houseCode);
                    batch.delete(houseRef);

                    batch.commit().addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "House deleted successfully", Toast.LENGTH_SHORT).show();
                        if (settingsDialog != null) {
                            settingsDialog.dismiss();
                        }
                        startActivity(new Intent(this, AuthActivity.class));
                        finishAffinity();
                    }).addOnFailureListener(e -> {
                        Toast.makeText(this, "Failed to delete house: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error finding roommates: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (expensesListener != null) expensesListener.remove();
    }
}

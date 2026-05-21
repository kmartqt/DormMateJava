package ph.edu.cnsc.dormmatejava;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChoresActivity extends AppCompatActivity implements ChoreAdapter.OnChoreInteractionListener {

    private String houseCode, userName;
    private RecyclerView rvChores;
    private ChoreAdapter adapter;
    private List<Chore> choreList = new ArrayList<>();
    private List<String> roommates = new ArrayList<>();
    private ListenerRegistration choreListener;
    private android.widget.ProgressBar progressBar;
    private View layoutEmptyState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chores);
        NavigationHelper.setupBottomNavigation(this, R.id.nav_chores);

        rvChores = findViewById(R.id.rv_chores);
        rvChores.setLayoutManager(new LinearLayoutManager(this));
        progressBar = findViewById(R.id.progress_bar);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        
        FloatingActionButton fabAdd = findViewById(R.id.fab_add_chore);
        fabAdd.setOnClickListener(v -> showAddChoreDialog());

        fetchUserData();
    }

    private void fetchUserData() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    userName = doc.getString("displayName");
                    houseCode = doc.getString("houseCode");

                    adapter = new ChoreAdapter(choreList, uid, userName, this);
                    rvChores.setAdapter(adapter);

                    if (houseCode != null && !houseCode.isEmpty()) {
                        listenToChores();
                        fetchRoommates();
                    }
                });
    }

    private void fetchRoommates() {
        FirebaseFirestore.getInstance().collection("users")
                .whereEqualTo("houseCode", houseCode)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    roommates.clear();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String name = doc.getString("displayName");
                        if (name != null) roommates.add(name);
                    }
                });
    }

    private void listenToChores() {
        if (choreListener != null) choreListener.remove();
        choreListener = FirebaseFirestore.getInstance().collection("chores")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    if (error != null) {
                        Log.e("Chores", "Error fetching list", error);
                        return;
                    }
                    if (value != null) {
                        List<Chore> allChores = value.toObjects(Chore.class);
                        choreList.clear();
                        // Filter out archived chores (legacy chores without the isArchived field are kept)
                        for (Chore c : allChores) {
                            if (!c.isArchived) {
                                choreList.add(c);
                            }
                        }
                        adapter.updateData(choreList);
                        if (layoutEmptyState != null) {
                            layoutEmptyState.setVisibility(choreList.isEmpty() ? View.VISIBLE : View.GONE);
                        }
                    }
                });
    }

    private void showAddChoreDialog() {
        if (roommates.isEmpty()) {
            Toast.makeText(this, "Still loading roommates...", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Assign a New Chore");

        View view = getLayoutInflater().inflate(R.layout.dialog_add_chore, null);
        builder.setView(view);

        TextInputEditText inputTitle = view.findViewById(R.id.et_chore_title);
        Spinner spinnerAssignee = view.findViewById(R.id.spinner_assignee);

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, roommates);
        spinnerAssignee.setAdapter(spinnerAdapter);

        builder.setPositiveButton("Assign", (dialog, which) -> {
            String title = inputTitle.getText().toString().trim();
            String assignee = spinnerAssignee.getSelectedItem().toString();
            
            if (!title.isEmpty()) {
                String currentUid = FirebaseAuth.getInstance().getUid();
                Map<String, Object> data = new HashMap<>();
                data.put("title", title);
                data.put("assignedTo", assignee);
                data.put("houseCode", houseCode);
                data.put("isCompleted", false);
                data.put("addedByUid", currentUid);
                data.put("addedByName", userName);
                data.put("isConfirmed", false);
                data.put("isArchived", false);
                
                FirebaseFirestore.getInstance().collection("chores").add(data);
                FirestoreManager.getInstance().logActivity(houseCode, userName + " assigned '" + title + "' to " + assignee);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    @Override
    public void onChoreCompleted(Chore chore, boolean isCompleted) {
        FirebaseFirestore.getInstance().collection("chores").document(chore.id)
                .update("isCompleted", isCompleted)
                .addOnSuccessListener(aVoid -> {
                    if (isCompleted) {
                        FirestoreManager.getInstance().logActivity(houseCode, userName + " completed '" + chore.title + "'");
                    } else {
                        FirestoreManager.getInstance().logActivity(houseCode, userName + " marked '" + chore.title + "' as incomplete");
                    }
                });
    }

    @Override
    public void onChoreConfirmed(Chore chore) {
        FirebaseFirestore.getInstance().collection("chores").document(chore.id)
                .update("isConfirmed", true)
                .addOnSuccessListener(aVoid -> {
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " confirmed '" + chore.title + "' is completed.");
                    Toast.makeText(this, "Chore confirmed!", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onChoreArchived(Chore chore) {
        FirebaseFirestore.getInstance().collection("chores").document(chore.id)
                .update("isArchived", true)
                .addOnSuccessListener(aVoid -> {
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " archived '" + chore.title + "'");
                    Toast.makeText(this, "Chore archived!", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (choreListener != null) choreListener.remove();
    }
}

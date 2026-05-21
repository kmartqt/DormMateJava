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

public class GroceryActivity extends AppCompatActivity implements GroceryAdapter.OnGroceryInteractionListener {

    private String houseCode, userName;
    private RecyclerView rvGrocery;
    private GroceryAdapter adapter;
    private List<ShoppingItem> shoppingList = new ArrayList<>();
    private List<String> roommates = new ArrayList<>();
    private ListenerRegistration groceryListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_grocery);
        NavigationHelper.setupBottomNavigation(this, R.id.nav_grocery);

        rvGrocery = findViewById(R.id.rv_grocery);
        rvGrocery.setLayoutManager(new LinearLayoutManager(this));
        
        FloatingActionButton fabAdd = findViewById(R.id.fab_add_grocery);
        fabAdd.setOnClickListener(v -> showAddItemDialog());

        fetchUserData();
    }

    private void fetchUserData() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    userName = doc.getString("displayName");
                    houseCode = doc.getString("houseCode");

                    adapter = new GroceryAdapter(shoppingList, uid, userName, this);
                    rvGrocery.setAdapter(adapter);

                    if (houseCode != null && !houseCode.isEmpty()) {
                        listenToGroceryList();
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
                    roommates.add("Anyone"); // Default assignment
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String name = doc.getString("displayName");
                        if (name != null) {
                            roommates.add(name);
                        }
                    }
                });
    }

    private void listenToGroceryList() {
        if (groceryListener != null) groceryListener.remove();
        groceryListener = FirebaseFirestore.getInstance().collection("shopping_list")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("Grocery", "Error fetching list", error);
                        return;
                    }
                    if (value != null) {
                        List<ShoppingItem> allItems = value.toObjects(ShoppingItem.class);
                        shoppingList.clear();
                        // Filter out archived items
                        for (ShoppingItem item : allItems) {
                            if (!item.isArchived) {
                                shoppingList.add(item);
                            }
                        }
                        adapter.updateData(shoppingList);
                    }
                });
    }

    private void showAddItemDialog() {
        if (roommates.isEmpty()) {
            Toast.makeText(this, "Still loading roommates...", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Grocery Item");

        View view = getLayoutInflater().inflate(R.layout.dialog_add_grocery, null);
        builder.setView(view);

        TextInputEditText inputName = view.findViewById(R.id.et_grocery_name);
        Spinner spinnerAssignee = view.findViewById(R.id.spinner_assignee);

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, roommates);
        spinnerAssignee.setAdapter(spinnerAdapter);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String name = inputName.getText().toString().trim();
            String assignee = spinnerAssignee.getSelectedItem().toString();
            
            if (!name.isEmpty()) {
                String currentUid = FirebaseAuth.getInstance().getUid();
                Map<String, Object> data = new HashMap<>();
                data.put("name", name);
                data.put("houseCode", houseCode);
                data.put("addedBy", userName);
                data.put("addedByUid", currentUid);
                data.put("assignedTo", assignee);
                data.put("isChecked", false);
                data.put("isConfirmed", false);
                data.put("isArchived", false);
                
                FirebaseFirestore.getInstance().collection("shopping_list").add(data)
                        .addOnSuccessListener(doc -> {
                            FirestoreManager.getInstance().logActivity(houseCode, userName + " added grocery: " + name + " (Assigned to: " + assignee + ")");
                        });
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    @Override
    public void onCheckChanged(ShoppingItem item, boolean isChecked) {
        FirebaseFirestore.getInstance().collection("shopping_list").document(item.id)
                .update("isChecked", isChecked)
                .addOnSuccessListener(aVoid -> {
                    if (isChecked) {
                        FirestoreManager.getInstance().logActivity(houseCode, userName + " marked grocery '" + item.name + "' as bought.");
                    } else {
                        FirestoreManager.getInstance().logActivity(houseCode, userName + " marked grocery '" + item.name + "' as needed.");
                    }
                });
    }

    @Override
    public void onConfirmClicked(ShoppingItem item) {
        FirebaseFirestore.getInstance().collection("shopping_list").document(item.id)
                .update("isConfirmed", true)
                .addOnSuccessListener(aVoid -> {
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " confirmed grocery '" + item.name + "' was bought.");
                    Toast.makeText(this, "Grocery purchase confirmed!", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onArchiveClicked(ShoppingItem item) {
        FirebaseFirestore.getInstance().collection("shopping_list").document(item.id)
                .update("isArchived", true)
                .addOnSuccessListener(aVoid -> {
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " archived grocery item '" + item.name + "'.");
                    Toast.makeText(this, "Grocery item archived!", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onDeleteClicked(ShoppingItem item) {
        FirebaseFirestore.getInstance().collection("shopping_list").document(item.id).delete()
                .addOnSuccessListener(aVoid -> {
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " deleted grocery item '" + item.name + "'.");
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (groceryListener != null) groceryListener.remove();
    }
}

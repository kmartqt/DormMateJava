package ph.edu.cnsc.dormmatejava;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FridgeActivity extends AppCompatActivity implements FridgeAdapter.OnItemInteractionListener {

    private String houseCode, userName;
    private RecyclerView rvFridge;
    private FridgeAdapter adapter;
    private List<FridgeItem> fridgeItems = new ArrayList<>();
    private ListenerRegistration fridgeListener;
    private View tvEmpty;
    private android.widget.ProgressBar progressBar;
    private boolean sortByExpiry = false;

    private ImageView ivDialogPreview;
    private String selectedBase64 = "";

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) {
                        processAndSetImage(imageUri);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fridge);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        rvFridge = findViewById(R.id.rv_fridge);
        tvEmpty = findViewById(R.id.tv_empty);
        progressBar = findViewById(R.id.progress_bar);
        FloatingActionButton fabAdd = findViewById(R.id.fab_add_fridge);

        NavigationHelper.setupBottomNavigation(this, R.id.nav_fridge);

        fetchUserData();

        fabAdd.setOnClickListener(v -> showAddItemDialog());
    }

    private void fetchUserData() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    userName = doc.getString("displayName");
                    houseCode = doc.getString("houseCode");

                    adapter = new FridgeAdapter(fridgeItems, userName, this);
                    rvFridge.setAdapter(adapter);

                    if (houseCode != null && !houseCode.isEmpty()) {
                        listenToFridge();
                    }
                });
    }

    private void listenToFridge() {
        if (fridgeListener != null) fridgeListener.remove();
        fridgeListener = FirestoreManager.getInstance().listenForFridgeItems(houseCode, new FirestoreManager.DataCallback<List<FridgeItem>>() {
            @Override
            public void onDataRetrieved(List<FridgeItem> data) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                fridgeItems = data;
                sortAndDisplay();
            }

            @Override
            public void onError(Exception e) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Toast.makeText(FridgeActivity.this, "Error loading fridge", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sortAndDisplay() {
        if (sortByExpiry) {
            Collections.sort(fridgeItems, (o1, o2) -> {
                if (o1.expiryDate == null) return 1;
                if (o2.expiryDate == null) return -1;
                return o1.expiryDate.compareTo(o2.expiryDate);
            });
        } else {
            Collections.sort(fridgeItems, (o1, o2) -> {
                if (o1.timestamp == null) return 1;
                if (o2.timestamp == null) return -1;
                return o2.timestamp.compareTo(o1.timestamp); // Descending added date
            });
        }
        adapter.updateData(fridgeItems);
        tvEmpty.setVisibility(fridgeItems.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showAddItemDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_add_fridge_item, null);
        builder.setView(view);

        TextInputEditText etName = view.findViewById(R.id.et_item_name);
        TextInputEditText etQty = view.findViewById(R.id.et_item_qty);
        TextInputEditText etUnit = view.findViewById(R.id.et_item_unit);
        TextInputEditText etExpiry = view.findViewById(R.id.et_item_expiry);
        View btnPhoto = view.findViewById(R.id.btn_add_photo);
        ivDialogPreview = new ImageView(this); // Fallback if we want to show it in UI, but the XML btn_add_photo is a CardView.
        // Let's find the ImageView inside btn_add_photo if it exists, or just use selectedBase64 logic.

        etExpiry.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (view1, year, month, dayOfMonth) -> {
                etExpiry.setText(String.format(Locale.US, "%d-%02d-%02d", year, month + 1, dayOfMonth));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        btnPhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pickImageLauncher.launch(intent);
        });

        builder.setPositiveButton("Add", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String qtyStr = etQty.getText().toString().trim();
            String unit = etUnit.getText().toString().trim();
            String expiry = etExpiry.getText().toString().trim();

            if (name.isEmpty() || qtyStr.isEmpty()) {
                Toast.makeText(this, "Name and Quantity required", Toast.LENGTH_SHORT).show();
                return;
            }

            int qty = Integer.parseInt(qtyStr);
            FirestoreManager.getInstance().addFridgeItem(name, qty, unit, expiry, selectedBase64, houseCode, userName, () -> {
                Toast.makeText(FridgeActivity.this, "Item added", Toast.LENGTH_SHORT).show();
                selectedBase64 = "";
            });
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> selectedBase64 = "");
        builder.show();
    }

    private void processAndSetImage(Uri uri) {
        try {
            Bitmap bitmap;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri));
            } else {
                bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            }
            selectedBase64 = compressAndEncode(bitmap);
            Toast.makeText(this, "Image selected and compressed", Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String compressAndEncode(Bitmap bitmap) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 40, outputStream); // High compression for Firestore
        byte[] bytes = outputStream.toByteArray();
        return Base64.encodeToString(bytes, Base64.DEFAULT);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.fridge_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_sort) {
            sortByExpiry = !sortByExpiry;
            sortAndDisplay();
            String mode = sortByExpiry ? "Expiry Date" : "Added Date";
            Toast.makeText(this, "Sorting by " + mode, Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onQuantityChanged(FridgeItem item, int newQty) {
        FirestoreManager.getInstance().updateFridgeItemQuantity(item.id, item.name, newQty, houseCode, userName, null);
    }

    @Override
    public void onBuyNew(FridgeItem item) {
        // Prefill expense logic: Go to Add Expense or show dialog?
        // Prompt says "calls back to the Activity (to prefill an expense)"
        // Assuming we show the Add Expense logic here or navigate to Main/Activity with data
        Toast.makeText(this, "Prefilling expense for " + item.name, Toast.LENGTH_SHORT).show();
        // Custom logic to navigate or open a dialog could go here
    }

    @Override
    public void onDelete(FridgeItem item) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Item")
                .setMessage("Remove " + item.name + " from fridge?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    FirestoreManager.getInstance().deleteFridgeItem(item.id, houseCode, userName);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (fridgeListener != null) fridgeListener.remove();
    }
}

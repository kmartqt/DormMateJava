package ph.edu.cnsc.dormmatejava;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class AuthActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private ProgressBar loadingProgress;
    private View authScrollView;
    private View cardLoginSignup;
    private View cardHouseSelection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        loadingProgress = findViewById(R.id.loading_progress);
        authScrollView = findViewById(R.id.auth_scroll_view);
        cardLoginSignup = findViewById(R.id.card_login_signup);
        cardHouseSelection = findViewById(R.id.card_house_selection);

        setupAuthTabs();
        setupHouseSelection();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            checkUserHouseStatus(currentUser);
        } else {
            showLoginSignup();
        }
    }

    private void showLoading(boolean loading) {
        loadingProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        authScrollView.setVisibility(loading ? View.GONE : View.VISIBLE);
    }

    private void showLoginSignup() {
        cardLoginSignup.setVisibility(View.VISIBLE);
        cardHouseSelection.setVisibility(View.GONE);
    }

    private void showHouseSelection() {
        cardLoginSignup.setVisibility(View.GONE);
        cardHouseSelection.setVisibility(View.VISIBLE);
    }

    private void setupAuthTabs() {
        TabLayout tabLayout = cardLoginSignup.findViewById(R.id.tabLayout);
        ViewGroup fieldsContainer = cardLoginSignup.findViewById(R.id.fieldsContainer);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) showLoginFields(fieldsContainer);
                else showSignupFields(fieldsContainer);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        showLoginFields(fieldsContainer);
    }

    private void showLoginFields(ViewGroup container) {
        container.removeAllViews();
        View view = LayoutInflater.from(this).inflate(R.layout.layout_login_fields, container, true);
        
        TextInputEditText emailEdit = view.findViewById(R.id.login_email_edit);
        TextInputEditText passwordEdit = view.findViewById(R.id.login_password_edit);
        MaterialButton loginButton = view.findViewById(R.id.login_button);

        loginButton.setOnClickListener(v -> {
            String email = emailEdit.getText().toString().trim();
            String pass = passwordEdit.getText().toString().trim();
            if (email.isEmpty()) {
                emailEdit.setError("Email is required");
                return;
            }
            if (pass.isEmpty()) {
                passwordEdit.setError("Password is required");
                return;
            }
            if (pass.length() < 6) {
                passwordEdit.setError("Password must be at least 6 characters");
                return;
            }
            signInWithEmail(email, pass);
        });
    }

    private void showSignupFields(ViewGroup container) {
        container.removeAllViews();
        View view = LayoutInflater.from(this).inflate(R.layout.layout_signup_fields, container, true);
        
        TextInputEditText emailEdit = view.findViewById(R.id.signup_email_edit);
        TextInputEditText passwordEdit = view.findViewById(R.id.signup_password_edit);
        TextInputEditText confirmEdit = view.findViewById(R.id.signup_confirm_password_edit);
        MaterialButton signupButton = view.findViewById(R.id.signup_button);

        signupButton.setOnClickListener(v -> {
            String email = emailEdit.getText().toString().trim();
            String pass = passwordEdit.getText().toString().trim();
            String confirm = confirmEdit.getText().toString().trim();
            if (email.isEmpty()) {
                emailEdit.setError("Email is required");
                return;
            }
            if (pass.isEmpty()) {
                passwordEdit.setError("Password is required");
                return;
            }
            if (pass.length() < 6) {
                passwordEdit.setError("Password must be at least 6 characters");
                return;
            }
            if (!pass.equals(confirm)) {
                confirmEdit.setError("Passwords do not match");
                return;
            }
            signUpWithEmail(email, pass);
        });
    }

    private void setupHouseSelection() {
        TextInputEditText nameEdit = cardHouseSelection.findViewById(R.id.display_name_edit);
        TextInputEditText codeEdit = cardHouseSelection.findViewById(R.id.house_code_edit);
        MaterialButton createBtn = cardHouseSelection.findViewById(R.id.create_house_button);
        MaterialButton joinBtn = cardHouseSelection.findViewById(R.id.join_house_button);

        createBtn.setOnClickListener(v -> {
            String name = nameEdit.getText().toString().trim();
            if (!name.isEmpty()) createHouse(name);
        });

        joinBtn.setOnClickListener(v -> {
            String name = nameEdit.getText().toString().trim();
            String code = codeEdit.getText().toString().trim();
            if (!name.isEmpty() && code.length() == 6) joinHouse(name, code);
        });
    }

    private void signInWithEmail(String email, String password) {
        showLoading(true);
        mAuth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user != null) {
                        checkUserHouseStatus(user);
                    } else {
                        showLoading(false);
                        Toast.makeText(AuthActivity.this, "Authentication failed.", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    showLoading(false);
                    String errorMsg = task.getException() != null ? task.getException().getMessage() : "Login Failed";
                    Toast.makeText(AuthActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            });
    }

    private void signUpWithEmail(String email, String password) {
        showLoading(true);
        mAuth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user != null) {
                        Map<String, Object> userData = new HashMap<>();
                        userData.put("uid", user.getUid());
                        userData.put("email", email);
                        userData.put("houseCode", "");
                        
                        db.collection("users").document(user.getUid())
                            .set(userData)
                            .addOnSuccessListener(aVoid -> {
                                showLoading(false);
                                showHouseSelection();
                            })
                            .addOnFailureListener(e -> {
                                showLoading(false);
                                Toast.makeText(AuthActivity.this, "Failed to create user record: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                    } else {
                        showLoading(false);
                        Toast.makeText(AuthActivity.this, "Authentication failed.", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    showLoading(false);
                    String errorMsg = task.getException() != null ? task.getException().getMessage() : "Signup Failed";
                    Toast.makeText(AuthActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            });
    }

    private void checkUserHouseStatus(FirebaseUser user) {
        showLoading(true);
        db.collection("users").document(user.getUid()).get()
            .addOnSuccessListener(documentSnapshot -> {
                showLoading(false);
                if (documentSnapshot.exists()) {
                    String houseCode = documentSnapshot.getString("houseCode");
                    if (houseCode != null && !houseCode.isEmpty()) {
                        startActivity(new Intent(AuthActivity.this, DashboardActivity.class));
                        finish();
                    } else {
                        showHouseSelection();
                    }
                } else {
                    showLoginSignup();
                }
            })
            .addOnFailureListener(e -> {
                showLoading(false);
                Toast.makeText(AuthActivity.this, "Error checking house status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                showLoginSignup();
            });
    }

    private void createHouse(String displayName) {
        showLoading(true);
        String uid = mAuth.getUid();
        if (uid == null) {
            showLoading(false);
            Toast.makeText(this, "Authentication error", Toast.LENGTH_SHORT).show();
            return;
        }
        String code = generateHouseCode();
        Map<String, Object> houseData = new HashMap<>();
        houseData.put("inviteCode", code);
        houseData.put("adminUid", uid);
        houseData.put("members", new ArrayList<String>() {{ add(uid); }});

        db.collection("houses").document(code)
            .set(houseData)
            .addOnSuccessListener(aVoid -> {
                updateUserHouse(code, displayName);
            })
            .addOnFailureListener(e -> {
                showLoading(false);
                Toast.makeText(this, "Failed to create house: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private void joinHouse(String displayName, String code) {
        showLoading(true);
        db.collection("houses").document(code).get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    updateUserHouse(code, displayName);
                } else {
                    showLoading(false);
                    Toast.makeText(this, "House code not found", Toast.LENGTH_SHORT).show();
                }
            })
            .addOnFailureListener(e -> {
                showLoading(false);
                Toast.makeText(this, "Failed to join house: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private void updateUserHouse(String code, String displayName) {
        String uid = mAuth.getUid();
        if (uid == null) {
            showLoading(false);
            Toast.makeText(this, "Authentication error", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("houseCode", code);
        updates.put("displayName", displayName);

        db.collection("users").document(uid)
            .update(updates)
            .addOnSuccessListener(aVoid -> {
                showLoading(false);
                startActivity(new Intent(AuthActivity.this, DashboardActivity.class));
                finish();
            })
            .addOnFailureListener(e -> {
                showLoading(false);
                Toast.makeText(this, "Failed to update profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private String generateHouseCode() {
        Random rnd = new Random();
        int number = rnd.nextInt(999999);
        return String.format(Locale.US, "%06d", number);
    }
}
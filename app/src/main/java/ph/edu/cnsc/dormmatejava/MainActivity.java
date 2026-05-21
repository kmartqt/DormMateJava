package ph.edu.cnsc.dormmatejava;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;

public class MainActivity extends AppCompatActivity {

    private ProgressBar loadingProgress;
    private View authContainer;
    private ViewGroup contentWrapper;
    private AuthState currentState = AuthState.UNAUTHENTICATED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        
        View mainView = findViewById(R.id.main_container);
        ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        loadingProgress = findViewById(R.id.loading_progress);
        authContainer = findViewById(R.id.auth_container);
        contentWrapper = findViewById(R.id.content_wrapper);

        updateUI();
    }

    private void updateUI() {
        contentWrapper.removeAllViews();
        loadingProgress.setVisibility(View.GONE);
        authContainer.setVisibility(View.VISIBLE);

        switch (currentState) {
            case LOADING:
                loadingProgress.setVisibility(View.VISIBLE);
                authContainer.setVisibility(View.GONE);
                break;
            case UNAUTHENTICATED:
                showLoginSignupTabs();
                break;
            case AUTHENTICATED_NO_HOUSE:
                showHouseSelection();
                break;
            case AUTHENTICATED_WITH_HOUSE:
                // Handle authenticated state with house
                break;
        }
    }

    private void showLoginSignupTabs() {
        View tabsView = LayoutInflater.from(this).inflate(R.layout.layout_auth_tabs, contentWrapper, true);
        TabLayout tabLayout = tabsView.findViewById(R.id.tabLayout);
        ViewGroup fieldsContainer = tabsView.findViewById(R.id.fieldsContainer);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    showLoginFields(fieldsContainer);
                } else {
                    showSignupFields(fieldsContainer);
                }
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        showLoginFields(fieldsContainer);
    }

    private void showLoginFields(ViewGroup container) {
        container.removeAllViews();
        View loginView = LayoutInflater.from(this).inflate(R.layout.layout_login_fields, container, true);
        
        TextInputEditText emailEdit = loginView.findViewById(R.id.login_email_edit);
        TextInputEditText passwordEdit = loginView.findViewById(R.id.login_password_edit);
        MaterialButton loginButton = loginView.findViewById(R.id.login_button);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String email = emailEdit.getText().toString();
                String pass = passwordEdit.getText().toString();
                boolean isValid = email.contains("@") && email.contains(".") && pass.length() >= 6;
                loginButton.setEnabled(isValid);
            }
            @Override public void afterTextChanged(Editable s) {}
        };

        emailEdit.addTextChangedListener(watcher);
        passwordEdit.addTextChangedListener(watcher);
        loginButton.setEnabled(false);

        loginButton.setOnClickListener(v -> {
            setState(AuthState.LOADING);
            // Simulate network delay
            contentWrapper.postDelayed(() -> setState(AuthState.AUTHENTICATED_NO_HOUSE), 1500);
        });
    }

    private void showSignupFields(ViewGroup container) {
        container.removeAllViews();
        View signupView = LayoutInflater.from(this).inflate(R.layout.layout_signup_fields, container, true);
        
        TextInputEditText emailEdit = signupView.findViewById(R.id.signup_email_edit);
        TextInputEditText passwordEdit = signupView.findViewById(R.id.signup_password_edit);
        TextInputEditText confirmEdit = signupView.findViewById(R.id.signup_confirm_password_edit);
        MaterialButton signupButton = signupView.findViewById(R.id.signup_button);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String email = emailEdit.getText().toString();
                String pass = passwordEdit.getText().toString();
                String confirm = confirmEdit.getText().toString();
                boolean isValid = email.contains("@") && email.contains(".") && 
                                 pass.length() >= 6 && pass.equals(confirm);
                signupButton.setEnabled(isValid);
            }
            @Override public void afterTextChanged(Editable s) {}
        };

        emailEdit.addTextChangedListener(watcher);
        passwordEdit.addTextChangedListener(watcher);
        confirmEdit.addTextChangedListener(watcher);
        signupButton.setEnabled(false);
    }

    private void showHouseSelection() {
        View houseView = LayoutInflater.from(this).inflate(R.layout.layout_house_selection, contentWrapper, true);
        
        TextInputEditText nameEdit = houseView.findViewById(R.id.display_name_edit);
        TextInputEditText codeEdit = houseView.findViewById(R.id.house_code_edit);
        MaterialButton createBtn = houseView.findViewById(R.id.create_house_button);
        MaterialButton joinBtn = houseView.findViewById(R.id.join_house_button);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String name = nameEdit.getText().toString();
                String code = codeEdit.getText().toString();
                createBtn.setEnabled(!name.isEmpty());
                joinBtn.setEnabled(!name.isEmpty() && code.length() == 6);
            }
            @Override public void afterTextChanged(Editable s) {}
        };

        nameEdit.addTextChangedListener(watcher);
        codeEdit.addTextChangedListener(watcher);
        createBtn.setEnabled(false);
        joinBtn.setEnabled(false);
    }

    private void setState(AuthState state) {
        this.currentState = state;
        updateUI();
    }
}
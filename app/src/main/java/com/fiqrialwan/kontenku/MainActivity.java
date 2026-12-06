package com.fiqrialwan.kontenku;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;

public class MainActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseAuth.AuthStateListener authListener;

    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPassword;
    private TextInputLayout layoutConfirm;

    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;

    private TextView tvTitle;
    private TextView tvSubtitle;
    private TextView tvWelcome;
    private TextView tvError;

    private MaterialButton btnSubmit;
    private MaterialButton btnSwitch;

    private ProgressBar progressAuth;
    private View formContainer;

    private boolean registerMode = false;
    private AuthViewModel authModel;

    // Menyimpan permintaan yang sedang berjalan saat layar diputar.
    public static class AuthViewModel extends ViewModel {
        public Task<AuthResult> pendingAuth;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            bars.left,
                            bars.top,
                            bars.right,
                            bars.bottom
                    );

                    return insets;
                }
        );

        auth = FirebaseAuth.getInstance();

        authModel = new ViewModelProvider(this)
                .get(AuthViewModel.class);

        layoutEmail = findViewById(R.id.layoutEmail);
        layoutPassword = findViewById(R.id.layoutPassword);
        layoutConfirm = findViewById(R.id.layoutConfirm);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);

        tvTitle = findViewById(R.id.tvTitle);
        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvWelcome = findViewById(R.id.tvWelcome);
        tvError = findViewById(R.id.tvError);

        formContainer = findViewById(R.id.formContainer);
        progressAuth = findViewById(R.id.progressAuth);

        btnSubmit = findViewById(R.id.btnSubmit);
        btnSwitch = findViewById(R.id.btnSwitch);

        if (savedInstanceState != null) {
            registerMode = savedInstanceState.getBoolean(
                    "registerMode",
                    false
            );
        }

        btnSwitch.setOnClickListener(view -> {
            registerMode = !registerMode;

            clearErrors();
            etPassword.setText("");
            etConfirm.setText("");

            renderScreen();
        });

        btnSubmit.setOnClickListener(view -> submitAuth());

        authListener = firebaseAuth -> renderScreen();

        renderScreen();
    }

    @Override
    protected void onStart() {
        super.onStart();

        auth.addAuthStateListener(authListener);
        renderScreen();

        // Memasang kembali observer setelah kembali ke aplikasi
        // atau setelah Activity dibuat ulang karena rotasi.
        if (authModel.pendingAuth != null) {
            observeAuth();
        }
    }

    @Override
    protected void onStop() {
        auth.removeAuthStateListener(authListener);
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean("registerMode", registerMode);
        super.onSaveInstanceState(outState);
    }

    private void renderScreen() {
        boolean loading = authModel.pendingAuth != null;

        if (auth.getCurrentUser() != null) {
            openHome();
            return;
        }

        formContainer.setVisibility(View.VISIBLE);
        tvWelcome.setVisibility(View.GONE);
        btnSwitch.setVisibility(View.VISIBLE);
        tvSubtitle.setVisibility(View.VISIBLE);

        layoutConfirm.setVisibility(
                registerMode ? View.VISIBLE : View.GONE
        );

        tvTitle.setText(
                registerMode
                        ? R.string.register_title
                        : R.string.login_title
        );

        btnSubmit.setText(
                registerMode
                        ? R.string.register_action
                        : R.string.login_action
        );

        btnSwitch.setText(
                registerMode
                        ? R.string.to_login
                        : R.string.to_register
        );

        progressAuth.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnSubmit.setEnabled(!loading);
        btnSwitch.setEnabled(!loading);

        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        etConfirm.setEnabled(!loading);
    }

    private void openHome() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        Intent intent = new Intent(
                MainActivity.this,
                HomeActivity.class
        );

        startActivity(intent);
        finish();
    }

    private void clearErrors() {
        layoutEmail.setError(null);
        layoutPassword.setError(null);
        layoutConfirm.setError(null);

        tvError.setVisibility(View.GONE);
    }

    private String value(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString();
    }

    private void submitAuth() {
        // Mencegah permintaan login atau registrasi dikirim dua kali.
        if (authModel.pendingAuth != null) {
            return;
        }

        if (auth.getCurrentUser() != null) {
            openHome();
            return;
        }

        clearErrors();

        String email = value(etEmail).trim();
        String password = value(etPassword);
        String confirm = value(etConfirm);

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            layoutEmail.setError(
                    getString(R.string.error_email)
            );

            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            layoutPassword.setError(
                    getString(R.string.error_password_empty)
            );

            etPassword.requestFocus();
            return;
        }

        if (registerMode && password.length() < 6) {
            layoutPassword.setError(
                    getString(R.string.error_password_short)
            );

            etPassword.requestFocus();
            return;
        }

        if (registerMode && !password.equals(confirm)) {
            layoutConfirm.setError(
                    getString(R.string.error_confirm)
            );

            etConfirm.requestFocus();
            return;
        }

        Task<AuthResult> request;

        if (registerMode) {
            request = auth.createUserWithEmailAndPassword(
                    email,
                    password
            );
        } else {
            request = auth.signInWithEmailAndPassword(
                    email,
                    password
            );
        }

        authModel.pendingAuth = request;

        renderScreen();
        observeAuth();
    }

    private void observeAuth() {
        Task<AuthResult> request = authModel.pendingAuth;

        if (request == null) {
            return;
        }

        request.addOnCompleteListener(this, task -> {
            // Hanya menangani permintaan yang masih aktif.
            if (authModel.pendingAuth != request) {
                return;
            }

            authModel.pendingAuth = null;

            if (task.isSuccessful()) {
                etPassword.setText("");
                etConfirm.setText("");

                clearErrors();
                openHome();
            } else {
                renderScreen();
                showAuthError(task.getException());
            }
        });
    }

    private void showAuthError(Exception exception) {
        int message = R.string.error_auth;

        if (exception instanceof FirebaseNetworkException) {
            message = R.string.error_network;

        } else if (exception instanceof FirebaseTooManyRequestsException) {
            message = R.string.error_rate_limit;

        } else if (exception instanceof FirebaseAuthException) {
            String code =
                    ((FirebaseAuthException) exception).getErrorCode();

            switch (code) {
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    message = R.string.error_email_used;
                    break;

                case "ERROR_INVALID_EMAIL":
                    message = R.string.error_email;
                    break;

                case "ERROR_WEAK_PASSWORD":
                    message = R.string.error_password_short;
                    break;

                case "ERROR_USER_DISABLED":
                    message = R.string.error_disabled;
                    break;

                case "ERROR_OPERATION_NOT_ALLOWED":
                    message = R.string.error_provider;
                    break;

                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_INVALID_LOGIN_CREDENTIALS":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    message = R.string.error_credentials;
                    break;
            }
        }

        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }
}
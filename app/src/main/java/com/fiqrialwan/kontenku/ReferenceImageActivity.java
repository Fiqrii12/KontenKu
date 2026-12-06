package com.fiqrialwan.kontenku;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReferenceImageActivity extends AppCompatActivity {

    private ImageView ivReference;
    private TextView tvReferenceState;
    private ProgressBar progressReference;
    private MaterialButton btnRemoveReference;

    private SharedPreferences preferences;
    private ActivityResultLauncher<String[]> imagePicker;

    private final ExecutorService imageExecutor =
            Executors.newSingleThreadExecutor();

    private String preferenceKey;
    private String ownerUid;

    // Mencegah hasil pemuatan lama menimpa pilihan terbaru.
    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_reference_image);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.referenceRoot), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            bars.left, bars.top, bars.right, bars.bottom
                    );

                    return insets;
                }
        );

        ivReference = findViewById(R.id.ivReference);
        tvReferenceState = findViewById(R.id.tvReferenceState);
        progressReference = findViewById(R.id.progressReference);
        btnRemoveReference = findViewById(R.id.btnRemoveReference);

        MaterialButton btnBack =
                findViewById(R.id.btnReferenceBack);

        MaterialButton btnChoose =
                findViewById(R.id.btnChooseReference);

        preferences = getSharedPreferences(
                "content_image_references",
                MODE_PRIVATE
        );

        imagePicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    // Membatalkan pemilihan tidak mengubah referensi.
                    if (uri == null || preferenceKey == null) return;

                    try {
                        getContentResolver().takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        );

                        preferences.edit()
                                .putString(preferenceKey, uri.toString())
                                .apply();

                        loadReference();

                    } catch (SecurityException exception) {
                        tvReferenceState.setText(
                                R.string.reference_permission_error
                        );
                    }
                }
        );

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        String contentId = getIntent().getStringExtra(
                ContentDetailActivity.EXTRA_CONTENT_ID
        );

        if (user == null) {
            Toast.makeText(
                    this,
                    R.string.session_expired,
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        if (contentId == null
                || contentId.isEmpty()
                || contentId.contains("/")) {

            Toast.makeText(
                    this,
                    R.string.content_unavailable,
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        ownerUid = user.getUid();
        preferenceKey = ownerUid + "/" + contentId;

        btnBack.setOnClickListener(view -> finish());

        btnChoose.setOnClickListener(view ->
                imagePicker.launch(new String[]{"image/*"})
        );

        btnRemoveReference.setOnClickListener(view -> {
            preferences.edit().remove(preferenceKey).apply();
            loadReference();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (preferenceKey == null || isFinishing()) return;

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || !ownerUid.equals(user.getUid())) {
            finish();
            return;
        }

        loadReference();
    }

    private void loadReference() {
        final int currentVersion = ++loadVersion;

        String storedUri = preferences.getString(
                preferenceKey,
                null
        );

        ivReference.setImageDrawable(null);
        ivReference.setVisibility(View.GONE);

        if (storedUri == null) {
            progressReference.setVisibility(View.GONE);
            btnRemoveReference.setVisibility(View.GONE);
            tvReferenceState.setText(R.string.reference_empty);
            return;
        }

        progressReference.setVisibility(View.VISIBLE);
        btnRemoveReference.setVisibility(View.VISIBLE);
        tvReferenceState.setText(R.string.reference_loading);

        Uri uri = Uri.parse(storedUri);

        imageExecutor.execute(() -> {
            try {
                ImageDecoder.Source source =
                        ImageDecoder.createSource(
                                getContentResolver(),
                                uri
                        );

                Bitmap bitmap = ImageDecoder.decodeBitmap(
                        source,
                        (decoder, info, imageSource) -> {
                            int width = info.getSize().getWidth();
                            int height = info.getSize().getHeight();

                            float scale = Math.min(
                                    1f,
                                    1600f / Math.max(width, height)
                            );

                            decoder.setTargetSize(
                                    Math.max(1, Math.round(width * scale)),
                                    Math.max(1, Math.round(height * scale))
                            );

                            decoder.setAllocator(
                                    ImageDecoder.ALLOCATOR_SOFTWARE
                            );
                        }
                );

                runOnUiThread(() -> {
                    if (isDestroyed()
                            || isFinishing()
                            || currentVersion != loadVersion) {
                        bitmap.recycle();
                        return;
                    }

                    progressReference.setVisibility(View.GONE);

                    ivReference.setImageBitmap(bitmap);
                    ivReference.setVisibility(View.VISIBLE);

                    tvReferenceState.setText(
                            R.string.reference_ready
                    );
                });

            } catch (Exception exception) {
                runOnUiThread(() -> {
                    if (isDestroyed()
                            || isFinishing()
                            || currentVersion != loadVersion) {
                        return;
                    }

                    progressReference.setVisibility(View.GONE);
                    ivReference.setVisibility(View.GONE);

                    tvReferenceState.setText(
                            R.string.reference_error
                    );
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        imageExecutor.shutdownNow();
        super.onDestroy();
    }
}
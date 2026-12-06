package com.fiqrialwan.kontenku;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.text.DateFormat;
import java.util.Locale;

public class ContentDetailActivity extends AppCompatActivity {

    public static final String EXTRA_CONTENT_ID = "contentId";

    private TextView tvDetailTitle;
    private TextView tvDetailStatus;
    private TextView tvDetailPlatform;
    private TextView tvDetailCategory;
    private TextView tvDetailSchedule;
    private TextView tvDetailBody;
    private TextView tvDetailMessage;

    private MaterialButton btnDeleteContent;
    private MaterialButton btnEditContent;
    private MaterialButton btnReferenceImage;
    private MaterialButton btnDetailRetry;

    private ProgressBar progressDetail;
    private View detailBody;

    private DocumentReference reference;
    private ListenerRegistration registration;
    private DetailViewModel model;

    public static class DetailViewModel extends ViewModel {
        public ContentItem content;
        public Task<Void> pendingDelete;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_content_detail);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.contentDetailRoot),
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return insets;
                }
        );

        tvDetailTitle = findViewById(R.id.tvDetailTitle);
        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        tvDetailPlatform = findViewById(R.id.tvDetailPlatform);
        tvDetailCategory = findViewById(R.id.tvDetailCategory);
        tvDetailSchedule = findViewById(R.id.tvDetailSchedule);
        tvDetailBody = findViewById(R.id.tvDetailBody);
        tvDetailMessage = findViewById(R.id.tvDetailMessage);

        btnDeleteContent = findViewById(R.id.btnDeleteContent);
        btnEditContent = findViewById(R.id.btnEditContent);
        btnReferenceImage = findViewById(R.id.btnReferenceImage);
        btnDetailRetry = findViewById(R.id.btnDetailRetry);

        progressDetail = findViewById(R.id.progressDetail);
        detailBody = findViewById(R.id.detailBody);

        MaterialButton btnBack = findViewById(R.id.btnDetailBack);
        btnBack.setOnClickListener(view -> finish());

        model = new ViewModelProvider(this).get(DetailViewModel.class);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String contentId = getIntent().getStringExtra(EXTRA_CONTENT_ID);

        if (user == null) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (contentId == null || contentId.isEmpty() || contentId.contains("/")) {
            Toast.makeText(this, R.string.content_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        reference = FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .collection("contents")
                .document(contentId);

        btnEditContent.setOnClickListener(view -> openEdit());
        btnReferenceImage.setOnClickListener(view -> openReferenceImage());
        btnDeleteContent.setOnClickListener(view -> confirmDelete());

        btnDetailRetry.setOnClickListener(view -> {
            stopListening();
            startListening();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (reference == null || isFinishing()) {
            return;
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        if (model.content != null) {
            renderContent();
        }

        startListening();

        if (model.pendingDelete != null) {
            renderDeleting();
            observeDelete();
        }
    }

    @Override
    protected void onStop() {
        stopListening();
        super.onStop();
    }

    private void startListening() {
        if (registration != null) {
            return;
        }

        btnDetailRetry.setVisibility(View.GONE);
        tvDetailMessage.setVisibility(View.GONE);
        progressDetail.setVisibility(model.content == null ? View.VISIBLE : View.GONE);

        registration = reference.addSnapshotListener(
                MetadataChanges.INCLUDE,
                (snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (model.pendingDelete != null) {
                        renderDeleting();
                        return;
                    }

                    progressDetail.setVisibility(View.GONE);

                    if (error != null) {
                        stopListening();

                        int message = error.getCode()
                                == FirebaseFirestoreException.Code.PERMISSION_DENIED
                                ? R.string.contents_access_error
                                : R.string.contents_load_error;

                        showError(message);
                        return;
                    }

                    if (snapshot == null) {
                        stopListening();
                        showError(R.string.contents_load_error);
                        return;
                    }

                    if (!snapshot.exists()) {
                        if (snapshot.getMetadata().isFromCache()) {
                            showError(R.string.contents_cache_empty);
                        } else {
                            Toast.makeText(
                                    this,
                                    R.string.content_unavailable,
                                    Toast.LENGTH_LONG
                            ).show();
                            finish();
                        }
                        return;
                    }

                    model.content = new ContentItem(snapshot);
                    renderContent();

                    if (snapshot.getMetadata().isFromCache()) {
                        showMessage(R.string.detail_cached);
                    } else {
                        tvDetailMessage.setVisibility(View.GONE);
                    }
                }
        );
    }

    private void stopListening() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    private void renderContent() {
        ContentItem content = model.content;

        if (content == null) {
            return;
        }

        detailBody.setVisibility(View.VISIBLE);
        btnDetailRetry.setVisibility(View.GONE);
        progressDetail.setVisibility(View.GONE);

        boolean canModify = model.pendingDelete == null;
        btnEditContent.setEnabled(canModify);
        btnReferenceImage.setEnabled(canModify);
        btnDeleteContent.setEnabled(canModify);

        tvDetailTitle.setText(content.title);
        tvDetailStatus.setText(content.status);
        tvDetailPlatform.setText(content.platform);
        tvDetailCategory.setText(content.category);

        if (content.scheduledAt == null) {
            tvDetailSchedule.setText(R.string.content_date_missing);
        } else {
            DateFormat dateFormat = DateFormat.getDateInstance(
                    DateFormat.LONG,
                    Locale.forLanguageTag("id-ID")
            );
            tvDetailSchedule.setText(dateFormat.format(content.scheduledAt.toDate()));
        }

        if (content.notes == null || content.notes.trim().isEmpty()) {
            tvDetailBody.setText(R.string.notes_empty);
        } else {
            tvDetailBody.setText(content.notes);
        }
    }

    private void openEdit() {
        ContentItem content = model.content;

        if (content == null || model.pendingDelete != null) {
            return;
        }

        Intent intent = new Intent(this, ContentFormActivity.class);
        intent.putExtra(ContentFormActivity.EXTRA_EDIT_ID, content.id);
        intent.putExtra(ContentFormActivity.EXTRA_TITLE, content.title);
        intent.putExtra(ContentFormActivity.EXTRA_PLATFORM, content.platform);
        intent.putExtra(ContentFormActivity.EXTRA_CATEGORY, content.category);
        intent.putExtra(ContentFormActivity.EXTRA_STATUS, content.status);
        intent.putExtra(ContentFormActivity.EXTRA_NOTES, content.notes);

        long scheduleMillis = content.scheduledAt == null
                ? -1L
                : content.scheduledAt.toDate().getTime();

        intent.putExtra(ContentFormActivity.EXTRA_SCHEDULE, scheduleMillis);
        intent.putExtra(ContentFormActivity.EXTRA_REMINDER_ENABLED, content.reminderEnabled);
        intent.putExtra(ContentFormActivity.EXTRA_REMINDER_HOUR, content.reminderHour);
        intent.putExtra(ContentFormActivity.EXTRA_REMINDER_MINUTE, content.reminderMinute);
        startActivity(intent);
    }

    private void openReferenceImage() {
        ContentItem content = model.content;

        if (content == null || model.pendingDelete != null) {
            return;
        }

        Intent intent = new Intent(this, ReferenceImageActivity.class);
        intent.putExtra(EXTRA_CONTENT_ID, content.id);
        startActivity(intent);
    }

    private void confirmDelete() {
        if (model.content == null || model.pendingDelete != null) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_confirmation_title)
                .setMessage(getString(
                        R.string.delete_confirmation_message,
                        model.content.title
                ))
                .setNegativeButton(R.string.cancel_action, null)
                .setPositiveButton(
                        R.string.delete_content,
                        (dialog, which) -> deleteContent()
                )
                .show();
    }

    private void deleteContent() {
        if (model.pendingDelete != null) {
            return;
        }

        model.pendingDelete = reference.delete();
        renderDeleting();
        observeDelete();
    }

    private void renderDeleting() {
        btnEditContent.setEnabled(false);
        btnReferenceImage.setEnabled(false);
        btnDeleteContent.setEnabled(false);

        btnDetailRetry.setVisibility(View.GONE);
        progressDetail.setVisibility(View.VISIBLE);

        showMessage(R.string.content_deleting);
    }

    private void observeDelete() {
        Task<Void> request = model.pendingDelete;

        if (request == null) {
            return;
        }

        request.addOnCompleteListener(this, task -> {
            if (model.pendingDelete != request) {
                return;
            }

            model.pendingDelete = null;
            progressDetail.setVisibility(View.GONE);

            if (task.isSuccessful()) {
                ReminderManager.cancelReminder(this, reference.getId());

                DocumentReference userDocument = reference.getParent().getParent();

                if (userDocument != null) {
                    String imageKey = userDocument.getId() + "/" + reference.getId();

                    getSharedPreferences("content_image_references", MODE_PRIVATE)
                            .edit()
                            .remove(imageKey)
                            .apply();
                }

                Toast.makeText(this, R.string.content_deleted, Toast.LENGTH_LONG).show();
                finish();
            } else {
                btnEditContent.setEnabled(true);
                btnReferenceImage.setEnabled(true);
                btnDeleteContent.setEnabled(true);
                showMessage(R.string.content_delete_error);
            }
        });
    }

    private void showError(int message) {
        detailBody.setVisibility(View.GONE);
        btnDetailRetry.setVisibility(View.VISIBLE);
        showMessage(message);
    }

    private void showMessage(int message) {
        tvDetailMessage.setText(message);
        tvDetailMessage.setVisibility(View.VISIBLE);
    }
}
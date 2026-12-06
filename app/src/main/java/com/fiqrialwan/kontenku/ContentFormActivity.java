package com.fiqrialwan.kontenku;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class ContentFormActivity extends AppCompatActivity {

    public static final String EXTRA_EDIT_ID = "editId";
    public static final String EXTRA_TITLE = "editTitle";
    public static final String EXTRA_PLATFORM = "editPlatform";
    public static final String EXTRA_CATEGORY = "editCategory";
    public static final String EXTRA_STATUS = "editStatus";
    public static final String EXTRA_NOTES = "editNotes";
    public static final String EXTRA_SCHEDULE = "editSchedule";
    public static final String EXTRA_REMINDER_ENABLED = "editReminderEnabled";
    public static final String EXTRA_REMINDER_HOUR = "editReminderHour";
    public static final String EXTRA_REMINDER_MINUTE = "editReminderMinute";

    private TextInputLayout layoutContentTitle;
    private TextInputEditText etContentTitle;
    private TextInputEditText etContentNotes;

    private Spinner spPlatform;
    private Spinner spCategory;
    private Spinner spStatus;

    private MaterialButton btnSchedule;
    private MaterialButton btnSaveContent;

    private MaterialSwitch swReminder;
    private MaterialButton btnReminderTime;

    private ProgressBar progressSave;
    private TextView tvSaveMessage;

    private long scheduledMillis = -1;
    private int reminderHour = 9;
    private int reminderMinute = 0;
    private boolean editMode = false;

    private SaveViewModel saveModel;
    private ActivityResultLauncher<String> notificationPermissionLauncher;

    public static class SaveViewModel extends ViewModel {
        public Task<Void> pendingSave;
        public String documentId;
        public String title;
        public long scheduledMillis;
        public boolean reminderEnabled;
        public int reminderHour;
        public int reminderMinute;
        public String status;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_content_form);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.contentFormRoot), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            bars.left, bars.top, bars.right, bars.bottom
                    );

                    return insets;
                }
        );

        saveModel = new ViewModelProvider(this)
                .get(SaveViewModel.class);

        layoutContentTitle = findViewById(R.id.layoutContentTitle);
        etContentTitle = findViewById(R.id.etContentTitle);
        etContentNotes = findViewById(R.id.etContentNotes);

        spPlatform = findViewById(R.id.spPlatform);
        spCategory = findViewById(R.id.spCategory);
        spStatus = findViewById(R.id.spStatus);

        btnSchedule = findViewById(R.id.btnSchedule);
        btnSaveContent = findViewById(R.id.btnSaveContent);

        swReminder = findViewById(R.id.swReminder);
        btnReminderTime = findViewById(R.id.btnReminderTime);

        progressSave = findViewById(R.id.progressSave);
        tvSaveMessage = findViewById(R.id.tvSaveMessage);

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (!isGranted) {
                        Toast.makeText(this, "Izin notifikasi diperlukan untuk pengingat.", Toast.LENGTH_SHORT).show();
                    }
                }
        );

        swReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
            btnReminderTime.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (isChecked) {
                requestNotificationPermission();
            }
        });

        btnReminderTime.setOnClickListener(view -> chooseReminderTime());

        TextView tvFormHeading = findViewById(R.id.tvFormHeading);
        MaterialButton btnBack = findViewById(R.id.btnBack);

        String editId = getIntent().getStringExtra(EXTRA_EDIT_ID);

        editMode = editId != null && !editId.isEmpty();

        if (editMode && editId.contains("/")) {
            Toast.makeText(
                    this, R.string.content_unavailable, Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        if (editMode) {
            saveModel.documentId = editId;

            tvFormHeading.setText(R.string.edit_content);
            btnSaveContent.setText(R.string.save_changes);
        } else {
            tvFormHeading.setText(R.string.add_content);
            btnSaveContent.setText(R.string.save_content);
        }

        if (savedInstanceState != null) {
            scheduledMillis = savedInstanceState.getLong(
                    "scheduledMillis", -1
            );

            reminderHour = savedInstanceState.getInt("reminderHour", 9);
            reminderMinute = savedInstanceState.getInt("reminderMinute", 0);
            boolean enabled = savedInstanceState.getBoolean("reminderEnabled", false);

            swReminder.setChecked(enabled);
            btnReminderTime.setVisibility(enabled ? View.VISIBLE : View.GONE);

            saveModel.documentId = savedInstanceState.getString(
                    "documentId", saveModel.documentId
            );
        } else if (editMode) {
            fillEditForm();
        }

        updateScheduleLabel();
        updateReminderTimeLabel();

        btnBack.setOnClickListener(view -> finish());
        btnSchedule.setOnClickListener(view -> chooseDate());
        btnSaveContent.setOnClickListener(view -> saveContent());
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (isFinishing()) return;

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(
                    this, R.string.session_expired, Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        setSaving(saveModel.pendingSave != null);

        if (saveModel.pendingSave != null) {
            observeSave();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putLong("scheduledMillis", scheduledMillis);
        outState.putInt("reminderHour", reminderHour);
        outState.putInt("reminderMinute", reminderMinute);
        outState.putBoolean("reminderEnabled", swReminder.isChecked());
        outState.putString("documentId", saveModel.documentId);

        super.onSaveInstanceState(outState);
    }

    private void fillEditForm() {
        etContentTitle.setText(
                getIntent().getStringExtra(EXTRA_TITLE)
        );

        etContentNotes.setText(
                getIntent().getStringExtra(EXTRA_NOTES)
        );

        selectSpinner(
                spPlatform,
                getIntent().getStringExtra(EXTRA_PLATFORM)
        );

        selectSpinner(
                spCategory,
                getIntent().getStringExtra(EXTRA_CATEGORY)
        );

        selectSpinner(
                spStatus,
                getIntent().getStringExtra(EXTRA_STATUS)
        );

        scheduledMillis = getIntent().getLongExtra(
                EXTRA_SCHEDULE, -1
        );

        boolean enabled = getIntent().getBooleanExtra(
                EXTRA_REMINDER_ENABLED, false
        );

        reminderHour = getIntent().getIntExtra(EXTRA_REMINDER_HOUR, 9);
        reminderMinute = getIntent().getIntExtra(EXTRA_REMINDER_MINUTE, 0);

        swReminder.setChecked(enabled);
        btnReminderTime.setVisibility(enabled ? View.VISIBLE : View.GONE);
        updateReminderTimeLabel();
    }

    private void selectSpinner(Spinner spinner, String selectedValue) {
        if (selectedValue == null) return;

        for (int i = 0; i < spinner.getCount(); i++) {
            if (selectedValue.equals(
                    spinner.getItemAtPosition(i).toString()
            )) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private String value(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString().trim();
    }

    private void chooseDate() {
        Calendar calendar = Calendar.getInstance();

        if (scheduledMillis != -1) {
            calendar.setTimeInMillis(scheduledMillis);
        }

        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, day) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.clear();
                    selected.set(year, month, day);

                    scheduledMillis = selected.getTimeInMillis();

                    updateScheduleLabel();
                    tvSaveMessage.setVisibility(View.GONE);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        picker.show();
    }

    private void updateScheduleLabel() {
        if (scheduledMillis == -1L) {
            btnSchedule.setText(R.string.choose_schedule);
            return;
        }

        DateFormat dateFormat = DateFormat.getDateInstance(
                DateFormat.LONG,
                java.util.Locale.forLanguageTag("id-ID")
        );

        String date = dateFormat.format(new Date(scheduledMillis));
        btnSchedule.setText(getString(R.string.selected_schedule, date));
    }

    private void chooseReminderTime() {
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    reminderHour = hourOfDay;
                    reminderMinute = minute;
                    updateReminderTimeLabel();
                },
                reminderHour,
                reminderMinute,
                true
        );
        dialog.show();
    }

    private void updateReminderTimeLabel() {
        btnReminderTime.setText(
                getString(
                        R.string.content_reminder_time_selected,
                        reminderHour,
                        reminderMinute
                )
        );
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                );
            }
        }
    }

    private void saveContent() {
        if (saveModel.pendingSave != null) return;

        layoutContentTitle.setError(null);
        tvSaveMessage.setVisibility(View.GONE);

        String title = value(etContentTitle);

        if (title.isEmpty()) {
            layoutContentTitle.setError(
                    getString(R.string.content_title_required)
            );

            etContentTitle.requestFocus();
            return;
        }

        if (scheduledMillis == -1) {
            showMessage(R.string.content_schedule_required);
            return;
        }

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            showMessage(R.string.session_expired);
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (saveModel.documentId == null) {
            saveModel.documentId = db.collection("users")
                    .document(user.getUid())
                    .collection("contents")
                    .document()
                    .getId();
        }

        DocumentReference reference = db.collection("users")
                .document(user.getUid())
                .collection("contents")
                .document(saveModel.documentId);

        Map<String, Object> content = new HashMap<>();

        content.put("title", title);
        content.put("platform", spPlatform.getSelectedItem().toString());
        content.put("category", spCategory.getSelectedItem().toString());
        content.put("status", spStatus.getSelectedItem().toString());
        content.put("notes", value(etContentNotes));

        content.put(
                "scheduledAt",
                new Timestamp(new Date(scheduledMillis))
        );

        content.put("reminderEnabled", swReminder.isChecked());
        content.put("reminderHour", reminderHour);
        content.put("reminderMinute", reminderMinute);

        content.put("updatedAt", FieldValue.serverTimestamp());

        saveModel.title = title;
        saveModel.scheduledMillis = scheduledMillis;
        saveModel.reminderEnabled = swReminder.isChecked();
        saveModel.reminderHour = reminderHour;
        saveModel.reminderMinute = reminderMinute;
        saveModel.status = spPlatform.getSelectedItem() != null ? spStatus.getSelectedItem().toString() : "";

        if (editMode) {
            // Memperbarui dokumen yang sama.
            // createdAt tetap menggunakan waktu pembuatan awal.
            saveModel.pendingSave = reference.update(content);
        } else {
            content.put("createdAt", FieldValue.serverTimestamp());
            saveModel.pendingSave = reference.set(content);
        }

        setSaving(true);
        observeSave();
    }

    private void observeSave() {
        Task<Void> request = saveModel.pendingSave;

        if (request == null) return;

        request.addOnCompleteListener(this, task -> {
            if (saveModel.pendingSave != request) return;

            saveModel.pendingSave = null;
            setSaving(false);

            if (task.isSuccessful()) {
                ReminderManager.scheduleReminder(
                        this,
                        saveModel.documentId,
                        saveModel.title,
                        saveModel.scheduledMillis,
                        saveModel.reminderEnabled,
                        saveModel.reminderHour,
                        saveModel.reminderMinute,
                        saveModel.status
                );

                Toast.makeText(
                        this,
                        editMode
                                ? R.string.content_updated
                                : R.string.content_saved,
                        Toast.LENGTH_LONG
                ).show();

                finish();
            } else {
                Exception error = task.getException();

                if (error instanceof FirebaseFirestoreException) {
                    FirebaseFirestoreException.Code code =
                            ((FirebaseFirestoreException) error).getCode();

                    if (code == FirebaseFirestoreException
                            .Code.PERMISSION_DENIED) {

                        showMessage(R.string.content_permission_error);

                    } else if (code == FirebaseFirestoreException
                            .Code.NOT_FOUND) {

                        showMessage(R.string.content_unavailable);

                    } else {
                        showMessage(R.string.content_save_error);
                    }
                } else {
                    showMessage(R.string.content_save_error);
                }
            }
        });
    }

    private void setSaving(boolean saving) {
        progressSave.setVisibility(
                saving ? View.VISIBLE : View.GONE
        );

        btnSaveContent.setEnabled(!saving);
        btnSchedule.setEnabled(!saving);
        swReminder.setEnabled(!saving);
        btnReminderTime.setEnabled(!saving);

        etContentTitle.setEnabled(!saving);
        etContentNotes.setEnabled(!saving);

        spPlatform.setEnabled(!saving);
        spCategory.setEnabled(!saving);
        spStatus.setEnabled(!saving);

        if (saving) {
            showMessage(R.string.saving_content);
        } else {
            tvSaveMessage.setVisibility(View.GONE);
        }
    }

    private void showMessage(int message) {
        tvSaveMessage.setText(message);
        tvSaveMessage.setVisibility(View.VISIBLE);
    }
}
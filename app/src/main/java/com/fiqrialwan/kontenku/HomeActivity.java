package com.fiqrialwan.kontenku;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SearchView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.FirebaseUserMetadata;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseAuth.AuthStateListener authListener;
    private ListenerRegistration contentListener;
    private String listeningUserId;

    private TextView tvPageTitle;
    private TextView tvPageDescription;
    private TextView tvListState;
    private TextView tvHomeSummary;

    private TextView tvIdeasCount;
    private TextView tvProgressCount;
    private TextView tvReadyCount;
    private TextView tvPublishedCount;

    private TextView tvProfileAvatar;
    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private TextView tvProfileCreatedAt;

    private MaterialButton btnLogout;
    private MaterialButton btnAddContent;
    private MaterialButton btnRetry;
    private MaterialButton btnAboutApp;

    private android.widget.ImageView ivEmptyIllustration;
    private View emptyStateContainer;

    private BottomNavigationView bottomNavigation;
    private SearchView searchContents;
    private Spinner spStatusFilter;
    private RecyclerView recyclerContents;
    private ProgressBar progressContents;

    private View filterContainer;
    private View homeSummaryPanel;
    private View profilePanel;

    private ContentAdapter adapter;
    private AlertDialog logoutDialog;
    private AlertDialog aboutDialog;

    private final List<ContentItem> allContents = new ArrayList<>();

    private int selectedPage = R.id.nav_home;
    private int selectedStatusPosition = 0;
    private int loadError = 0;

    private String searchQuery = "";

    private boolean started = false;
    private boolean loading = true;
    private boolean fromCache = false;
    private boolean openingLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        // Gunakan langsung root dari layout yang ditampilkan.
        View homeRoot = getLayoutInflater().inflate(
                R.layout.activity_home,
                null
        );
        setContentView(homeRoot);

        ViewCompat.setOnApplyWindowInsetsListener(homeRoot, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.ime()
            );

            Insets navigationBars = insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars()
            );

            Insets safeArea = insets.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.statusBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );

            view.setPadding(
                    Math.max(bars.left, safeArea.left),
                    Math.max(bars.top, safeArea.top),
                    Math.max(bars.right, safeArea.right),
                    Math.max(0, bars.bottom - navigationBars.bottom)
            );

            return insets;
        });

        ViewCompat.requestApplyInsets(homeRoot);

        auth = FirebaseAuth.getInstance();

        tvPageTitle = findViewById(R.id.tvPageTitle);
        tvPageDescription = findViewById(R.id.tvPageDescription);
        tvListState = findViewById(R.id.tvListState);
        tvHomeSummary = findViewById(R.id.tvHomeSummary);

        tvIdeasCount = findViewById(R.id.tvIdeasCount);
        tvProgressCount = findViewById(R.id.tvProgressCount);
        tvReadyCount = findViewById(R.id.tvReadyCount);
        tvPublishedCount = findViewById(R.id.tvPublishedCount);

        tvProfileAvatar = findViewById(R.id.tvProfileAvatar);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfileCreatedAt = findViewById(R.id.tvProfileCreatedAt);

        btnLogout = findViewById(R.id.btnLogout);
        btnAddContent = findViewById(R.id.btnAddContent);
        btnRetry = findViewById(R.id.btnRetry);
        btnAboutApp = findViewById(R.id.btnAboutApp);

        emptyStateContainer = findViewById(R.id.emptyStateContainer);
        ivEmptyIllustration = findViewById(R.id.ivEmptyIllustration);

        bottomNavigation = findViewById(R.id.bottomNavigation);
        searchContents = findViewById(R.id.searchContents);
        spStatusFilter = findViewById(R.id.spStatusFilter);
        recyclerContents = findViewById(R.id.recyclerContents);
        progressContents = findViewById(R.id.progressContents);

        filterContainer = findViewById(R.id.filterContainer);
        homeSummaryPanel = findViewById(R.id.homeSummaryPanel);
        profilePanel = findViewById(R.id.profilePanel);

        adapter = new ContentAdapter();
        recyclerContents.setLayoutManager(new LinearLayoutManager(this));
        recyclerContents.setAdapter(adapter);

        if (savedInstanceState != null) {
            selectedPage = savedInstanceState.getInt(
                    "selectedPage",
                    R.id.nav_home
            );

            searchQuery = savedInstanceState.getString("searchQuery", "");

            selectedStatusPosition = savedInstanceState.getInt(
                    "selectedStatusPosition",
                    0
            );
        }

        if (selectedPage != R.id.nav_home
                && selectedPage != R.id.nav_contents
                && selectedPage != R.id.nav_profile) {
            selectedPage = R.id.nav_home;
        }

        if (searchQuery == null) {
            searchQuery = "";
        }

        if (selectedStatusPosition < 0
                || selectedStatusPosition >= spStatusFilter.getCount()) {
            selectedStatusPosition = 0;
        }

        spStatusFilter.setSelection(selectedStatusPosition);
        searchContents.setQuery(searchQuery, false);

        searchContents.setOnQueryTextListener(
                new SearchView.OnQueryTextListener() {
                    @Override
                    public boolean onQueryTextSubmit(String query) {
                        searchContents.clearFocus();
                        return true;
                    }

                    @Override
                    public boolean onQueryTextChange(String newText) {
                        searchQuery = newText == null ? "" : newText;
                        renderScreen();
                        return true;
                    }
                }
        );

        spStatusFilter.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id
                    ) {
                        selectedStatusPosition = position;
                        renderScreen();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        selectedStatusPosition = 0;
                        renderScreen();
                    }
                }
        );

        btnAddContent.setOnClickListener(view -> {
            Intent intent = new Intent(this, ContentFormActivity.class);
            startActivity(intent);
        });

        btnLogout.setOnClickListener(view -> showLogoutConfirmation());
        btnAboutApp.setOnClickListener(view -> showAboutApp());

        btnRetry.setOnClickListener(view -> {
            stopListening();
            startListening();
        });

        bottomNavigation.setOnItemSelectedListener(item -> {
            searchContents.clearFocus();
            selectedPage = item.getItemId();
            renderScreen();
            return true;
        });

        authListener = firebaseAuth -> {
            if (!started || openingLogin) {
                return;
            }

            FirebaseUser user = firebaseAuth.getCurrentUser();

            if (user == null) {
                stopListening();
                allContents.clear();
                adapter.submitList(new ArrayList<>());
                openLogin();
                return;
            }

            if (!user.getUid().equals(listeningUserId)) {
                stopListening();
                allContents.clear();
                adapter.submitList(new ArrayList<>());
                startListening();
            } else {
                renderScreen();
            }
        };

        bottomNavigation.setSelectedItemId(selectedPage);
        renderScreen();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        auth.addAuthStateListener(authListener);
    }

    @Override
    protected void onStop() {
        started = false;
        auth.removeAuthStateListener(authListener);
        stopListening();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (logoutDialog != null) {
            logoutDialog.dismiss();
        }

        if (aboutDialog != null) {
            aboutDialog.dismiss();
        }

        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt("selectedPage", selectedPage);
        outState.putString("searchQuery", searchQuery);
        outState.putInt("selectedStatusPosition", selectedStatusPosition);
        super.onSaveInstanceState(outState);
    }

    private void startListening() {
        FirebaseUser user = auth.getCurrentUser();

        if (!started
                || user == null
                || contentListener != null
                || openingLogin
                || isFinishing()) {
            return;
        }

        String userId = user.getUid();
        listeningUserId = userId;

        loading = true;
        loadError = 0;
        fromCache = false;
        renderScreen();

        contentListener = FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .collection("contents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    FirebaseUser currentUser = auth.getCurrentUser();

                    if (!started
                            || openingLogin
                            || isFinishing()
                            || isDestroyed()
                            || currentUser == null
                            || !userId.equals(currentUser.getUid())
                            || !userId.equals(listeningUserId)) {
                        return;
                    }

                    loading = false;

                    if (error != null || snapshot == null) {
                        boolean accessDenied = error != null
                                && error.getCode()
                                == FirebaseFirestoreException.Code.PERMISSION_DENIED;

                        loadError = accessDenied
                                ? R.string.contents_access_error
                                : R.string.contents_load_error;

                        stopListening();
                        renderScreen();
                        return;
                    }

                    loadError = 0;
                    fromCache = snapshot.getMetadata().isFromCache();

                    allContents.clear();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        allContents.add(new ContentItem(document));
                    }

                    renderScreen();
                });
    }

    private void stopListening() {
        if (contentListener != null) {
            contentListener.remove();
            contentListener = null;
        }

        listeningUserId = null;
    }

    private void renderScreen() {
        boolean isHome = selectedPage == R.id.nav_home;
        boolean isContents = selectedPage == R.id.nav_contents;
        boolean isProfile = selectedPage == R.id.nav_profile;

        searchContents.setVisibility(isContents ? View.VISIBLE : View.GONE);
        filterContainer.setVisibility(isContents ? View.VISIBLE : View.GONE);

        btnAddContent.setVisibility(
                isHome || isContents ? View.VISIBLE : View.GONE
        );

        tvPageDescription.setVisibility(
                isContents ? View.GONE : View.VISIBLE
        );

        profilePanel.setVisibility(isProfile ? View.VISIBLE : View.GONE);

        recyclerContents.setVisibility(View.GONE);
        homeSummaryPanel.setVisibility(View.GONE);
        tvListState.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
        if (emptyStateContainer != null) {
            emptyStateContainer.setVisibility(View.GONE);
        }

        progressContents.setVisibility(
                !isProfile && loading ? View.VISIBLE : View.GONE
        );

        if (isProfile) {
            tvPageTitle.setText(R.string.profile_heading);
            tvPageDescription.setText(R.string.kk_profile_description);
            renderProfile();
            return;
        }

        if (isHome) {
            tvPageTitle.setText(R.string.home_heading);
            tvPageDescription.setText(R.string.home_description);
        } else {
            tvPageTitle.setText(R.string.contents_heading);
        }

        if (loading) {
            return;
        }

        if (loadError != 0) {
            showListMessage(loadError);
            btnRetry.setVisibility(View.VISIBLE);
            return;
        }

        if (isHome) {
            if (fromCache && allContents.isEmpty()) {
                showListMessage(R.string.contents_cache_empty);
                return;
            }

            renderSummary();
            homeSummaryPanel.setVisibility(View.VISIBLE);

            if (fromCache) {
                showListMessage(R.string.contents_cached);
            }

            return;
        }

        renderFilteredContents();
    }

    private void renderProfile() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            tvProfileAvatar.setText(R.string.kk_profile_avatar_default);
            tvProfileName.setText(R.string.session_expired);
            tvProfileEmail.setText(R.string.kk_profile_email_unavailable);
            tvProfileCreatedAt.setText(R.string.kk_profile_date_unavailable);
            btnLogout.setEnabled(false);
            return;
        }

        btnLogout.setEnabled(true);

        String displayName = user.getDisplayName();

        if (displayName == null || displayName.trim().isEmpty()) {
            tvProfileName.setText(R.string.kk_profile_name_default);
            tvProfileAvatar.setText(R.string.kk_profile_avatar_default);
        } else {
            displayName = displayName.trim();
            tvProfileName.setText(displayName);
            tvProfileAvatar.setText(createInitials(displayName));
        }

        String email = user.getEmail();

        if (email == null || email.trim().isEmpty()) {
            tvProfileEmail.setText(R.string.kk_profile_email_unavailable);
        } else {
            tvProfileEmail.setText(email);
        }

        FirebaseUserMetadata metadata = user.getMetadata();

        if (metadata == null || metadata.getCreationTimestamp() <= 0) {
            tvProfileCreatedAt.setText(R.string.kk_profile_date_unavailable);
            return;
        }

        Date creationDate = new Date(metadata.getCreationTimestamp());

        DateFormat dateFormat = DateFormat.getDateInstance(
                DateFormat.LONG,
                Locale.forLanguageTag("id-ID")
        );

        tvProfileCreatedAt.setText(dateFormat.format(creationDate));
    }

    private String createInitials(String name) {
        String[] words = name.trim().split("\\s+");
        StringBuilder initials = new StringBuilder();
        int count = Math.min(words.length, 2);

        for (int i = 0; i < count; i++) {
            if (!words[i].isEmpty()) {
                initials.appendCodePoint(words[i].codePointAt(0));
            }
        }

        return initials.toString().toUpperCase(Locale.getDefault());
    }

    private MaterialAlertDialogBuilder createStudioDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(
                this,
                R.style.ThemeOverlay_KontenKu_StudioDialog
        );

        builder.setBackground(
                AppCompatResources.getDrawable(
                        builder.getContext(),
                        R.drawable.bg_kk_popup
                )
        );

        return builder;
    }

    private void showAboutApp() {
        if (isFinishing()
                || isDestroyed()
                || (aboutDialog != null && aboutDialog.isShowing())) {
            return;
        }

        aboutDialog = createStudioDialog()
                .setTitle(R.string.kk_profile_about_label)
                .setMessage(R.string.kk_profile_about_message)
                .setPositiveButton(android.R.string.ok, null)
                .create();

        aboutDialog.show();
    }

    private void showLogoutConfirmation() {
        if (isFinishing()
                || isDestroyed()
                || openingLogin
                || (logoutDialog != null && logoutDialog.isShowing())) {
            return;
        }

        logoutDialog = createStudioDialog()
                .setTitle(R.string.kk_profile_logout_title)
                .setMessage(R.string.kk_profile_logout_message)
                .setNegativeButton(R.string.kk_profile_cancel_action, null)
                .setPositiveButton(
                        R.string.logout_action,
                        (dialog, which) -> logout()
                )
                .create();

        logoutDialog.show();
    }

    private void logout() {
        btnLogout.setEnabled(false);
        stopListening();

        allContents.clear();
        adapter.submitList(new ArrayList<>());

        auth.signOut();
        openLogin();
    }

    private void renderSummary() {
        int ideas = 0;
        int inProgress = 0;
        int ready = 0;
        int published = 0;

        String[] statuses = getResources().getStringArray(
                R.array.content_statuses
        );

        for (ContentItem content : allContents) {
            if (statuses[0].equals(content.status)) {
                ideas++;
            } else if (statuses[1].equals(content.status)) {
                inProgress++;
            } else if (statuses[2].equals(content.status)) {
                ready++;
            } else if (statuses[3].equals(content.status)) {
                published++;
            }
        }

        tvHomeSummary.setText(String.valueOf(allContents.size()));
        tvIdeasCount.setText(String.valueOf(ideas));
        tvProgressCount.setText(String.valueOf(inProgress));
        tvReadyCount.setText(String.valueOf(ready));
        tvPublishedCount.setText(String.valueOf(published));
    }

    private void renderFilteredContents() {
        String keyword = searchQuery.trim().toLowerCase(Locale.ROOT);

        String[] filters = getResources().getStringArray(
                R.array.content_status_filters
        );

        if (selectedStatusPosition < 0
                || selectedStatusPosition >= filters.length) {
            selectedStatusPosition = 0;
        }

        String selectedStatus = filters[selectedStatusPosition];
        List<ContentItem> filtered = new ArrayList<>();

        for (ContentItem content : allContents) {
            String searchable = (
                    content.title + " "
                            + content.platform + " "
                            + content.category + " "
                            + content.status
            ).toLowerCase(Locale.ROOT);

            boolean matchesSearch = searchable.contains(keyword);
            boolean matchesStatus = selectedStatusPosition == 0
                    || selectedStatus.equals(content.status);

            if (matchesSearch && matchesStatus) {
                filtered.add(content);
            }
        }

        adapter.submitList(filtered);

        if (filtered.isEmpty()) {
            if (allContents.isEmpty()) {
                showListMessage(
                        fromCache
                                ? R.string.contents_cache_empty
                                : R.string.contents_empty
                );
            } else {
                showListMessage(R.string.contents_not_found);
            }
            return;
        }

        recyclerContents.setVisibility(View.VISIBLE);

        if (fromCache) {
            showListMessage(R.string.contents_cached);
        }
    }

    private void showListMessage(int message) {
        tvListState.setText(message);
        tvListState.setVisibility(View.VISIBLE);

        if (emptyStateContainer != null) {
            emptyStateContainer.setVisibility(View.VISIBLE);
        }

        if (ivEmptyIllustration != null) {
            if (message == R.string.contents_not_found) {
                ivEmptyIllustration.setImageResource(R.drawable.ic_illustration_empty_search);
                ivEmptyIllustration.setVisibility(View.VISIBLE);
            } else if (message == R.string.contents_load_error || message == R.string.contents_access_error) {
                ivEmptyIllustration.setImageResource(R.drawable.ic_illustration_empty_error);
                ivEmptyIllustration.setVisibility(View.VISIBLE);
            } else if (message == R.string.contents_empty || message == R.string.contents_cache_empty) {
                ivEmptyIllustration.setImageResource(R.drawable.ic_illustration_empty_contents);
                ivEmptyIllustration.setVisibility(View.VISIBLE);
            } else {
                ivEmptyIllustration.setVisibility(View.GONE);
            }
        }
    }

    private void openLogin() {
        if (openingLogin || isFinishing() || isDestroyed()) {
            return;
        }

        openingLogin = true;

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
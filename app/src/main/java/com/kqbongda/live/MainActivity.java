package com.kqbongda.live;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.kqbongda.live.ui.InfoSettingsFragment;
import com.kqbongda.live.ui.MatchesFragment;
import com.kqbongda.live.ui.RefreshableTab;
import com.kqbongda.live.ui.ScheduleFragment;
import com.kqbongda.live.ui.StandingsFragment;
import com.kqbongda.live.update.AppUpdateManager;
import com.kqbongda.live.update.ReleaseInfo;
import com.kqbongda.live.update.VersionComparator;
import com.kqbongda.live.util.GoalAlertMonitor;
import com.kqbongda.live.util.NetworkUtils;
import com.kqbongda.live.util.NotificationHelper;

import java.io.File;

/**
 * Modular host activity managing the 4 tab fragments, bottom navigation, and GitHub OTA updates.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_NOTIFICATION_PERMISSION = 101;
    private static final String KEY_CURRENT_TAB = "active_main_tab";
    private static final String[] TAB_TAGS = {"tab_matches", "tab_standings", "tab_schedule", "tab_info"};

    private int currentTab = 0;

    private FrameLayout btnCheckUpdate;
    private View viewUpdateDot;
    private ImageView btnRefresh;

    private LinearLayout navTabMatches, navTabStandings, navTabSchedule, navTabInfo;
    private FrameLayout navPillMatches, navPillStandings, navPillSchedule, navPillInfo;
    private ImageView ivNavMatches, ivNavStandings, ivNavSchedule, ivNavInfo;
    private TextView tvNavMatches, tvNavStandings, tvNavSchedule, tvNavInfo;

    // OTA Update State
    private boolean isCheckingUpdate = false;
    private File pendingInstallApkFile = null;
    private String pendingInstallVersion = "";
    private AppUpdateManager.DownloadHandle activeDownloadHandle = null;
    private AlertDialog activeUpdateDialog = null;

    private final ActivityResultLauncher<Intent> unknownSourcesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (pendingInstallApkFile != null && pendingInstallApkFile.exists()) {
                    if (AppUpdateManager.canInstallPackages(this)) {
                        File apk = pendingInstallApkFile;
                        pendingInstallApkFile = null;
                        AppUpdateManager.clearPendingInstallApk(this);
                        launchInstallerOrWarn(apk);
                    } else {
                        pendingInstallApkFile = null;
                        AppUpdateManager.clearPendingInstallApk(this);
                        Toast.makeText(this,
                                "Bạn chưa cấp quyền cài ứng dụng từ nguồn này.",
                                Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_CURRENT_TAB, 0);
        }

        NotificationHelper.createNotificationChannel(this);
        NotificationHelper.rescheduleSavedReminders(this);
        GoalAlertMonitor.syncBackgroundSchedule(this);
        requestNotificationPermission();

        initViews();
        switchTab(currentTab);
        checkForUpdatesSilently();
    }

    @Override
    protected void onResume() {
        super.onResume();
        File readyPending = AppUpdateManager.consumePendingInstallApkIfReady(this);
        if (readyPending != null) {
            pendingInstallApkFile = null;
            launchInstallerOrWarn(readyPending);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_CURRENT_TAB, currentTab);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activeDownloadHandle != null) {
            activeDownloadHandle.cancel();
            activeDownloadHandle = null;
        }
    }

    private void initViews() {
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate);
        viewUpdateDot = findViewById(R.id.viewUpdateDot);
        btnRefresh = findViewById(R.id.btnRefresh);

        navTabMatches = findViewById(R.id.navTabMatches);
        navTabStandings = findViewById(R.id.navTabStandings);
        navTabSchedule = findViewById(R.id.navTabSchedule);
        navTabInfo = findViewById(R.id.navTabInfo);

        navPillMatches = findViewById(R.id.navPillMatches);
        navPillStandings = findViewById(R.id.navPillStandings);
        navPillSchedule = findViewById(R.id.navPillSchedule);
        navPillInfo = findViewById(R.id.navPillInfo);

        ivNavMatches = findViewById(R.id.ivNavMatches);
        ivNavStandings = findViewById(R.id.ivNavStandings);
        ivNavSchedule = findViewById(R.id.ivNavSchedule);
        ivNavInfo = findViewById(R.id.ivNavInfo);

        tvNavMatches = findViewById(R.id.tvNavMatches);
        tvNavStandings = findViewById(R.id.tvNavStandings);
        tvNavSchedule = findViewById(R.id.tvNavSchedule);
        tvNavInfo = findViewById(R.id.tvNavInfo);

        navTabMatches.setOnClickListener(v -> switchTab(0));
        navTabStandings.setOnClickListener(v -> switchTab(1));
        navTabSchedule.setOnClickListener(v -> switchTab(2));
        navTabInfo.setOnClickListener(v -> switchTab(3));

        btnCheckUpdate.setOnClickListener(v -> checkForUpdatesManually());
        btnRefresh.setOnClickListener(v -> {
            startRefreshAnimation();
            Fragment active = getSupportFragmentManager().findFragmentByTag(TAB_TAGS[currentTab]);
            if (active instanceof RefreshableTab) {
                ((RefreshableTab) active).refreshData(true);
            } else {
                stopRefreshAnimation();
            }
        });
    }

    private void switchTab(int tabIndex) {
        currentTab = tabIndex;
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();

        for (int i = 0; i < TAB_TAGS.length; i++) {
            Fragment f = fm.findFragmentByTag(TAB_TAGS[i]);
            if (i == tabIndex) {
                if (f == null) {
                    f = createTabFragment(i);
                    tx.add(R.id.fragmentContainer, f, TAB_TAGS[i]);
                } else {
                    tx.show(f);
                }
            } else if (f != null && !f.isHidden()) {
                tx.hide(f);
            }
        }
        tx.commitAllowingStateLoss();

        int green = ContextCompat.getColor(this, R.color.accent_green);
        int muted = ContextCompat.getColor(this, R.color.text_muted);

        updateNavTabState(navPillMatches, ivNavMatches, tvNavMatches, tabIndex == 0, green, muted);
        updateNavTabState(navPillStandings, ivNavStandings, tvNavStandings, tabIndex == 1, green, muted);
        updateNavTabState(navPillSchedule, ivNavSchedule, tvNavSchedule, tabIndex == 2, green, muted);
        updateNavTabState(navPillInfo, ivNavInfo, tvNavInfo, tabIndex == 3, green, muted);
    }

    private Fragment createTabFragment(int index) {
        switch (index) {
            case 1: return new StandingsFragment();
            case 2: return new ScheduleFragment();
            case 3: return new InfoSettingsFragment();
            default: return new MatchesFragment();
        }
    }

    private void updateNavTabState(FrameLayout pill, ImageView icon, TextView label,
                                   boolean active, int activeColor, int mutedColor) {
        if (pill != null) {
            pill.setBackgroundResource(active ? R.drawable.bg_nav_active_pill : 0);
        }
        icon.setColorFilter(active ? activeColor : mutedColor);
        label.setTextColor(active ? activeColor : mutedColor);
    }

    public void requestNotificationPermissionFromChild() {
        requestNotificationPermission();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_NOTIFICATION_PERMISSION);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "🔔 Đã bật quyền nhận thông báo trận đấu!", Toast.LENGTH_SHORT).show();
            }
        }
    }

    public void startRefreshAnimation() {
        RotateAnimation rotate = new RotateAnimation(0, 360,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        rotate.setDuration(700);
        rotate.setRepeatCount(Animation.INFINITE);
        btnRefresh.startAnimation(rotate);
    }

    public void stopRefreshAnimation() {
        if (btnRefresh != null) {
            btnRefresh.clearAnimation();
        }
    }

    // =========================================================================
    // GitHub OTA Auto-Updater Flow
    // =========================================================================

    private void checkForUpdatesSilently() {
        if (!NetworkUtils.isNetworkAvailable(this)) return;
        AppUpdateManager.getInstance().checkForUpdates(new AppUpdateManager.CheckCallback() {
            @Override
            public void onUpdateAvailable(ReleaseInfo release) {
                if (isFinishing() || isDestroyed()) return;
                updateOtaIndicator(true);
            }

            @Override
            public void onUpToDate(String currentVersion, ReleaseInfo latestRelease) {
                if (isFinishing() || isDestroyed()) return;
                updateOtaIndicator(false);
            }

            @Override
            public void onError(String errorMessage) {
                // Silent check ignores transient errors
            }
        });
    }

    public void checkForUpdatesManually() {
        if (activeUpdateDialog != null && activeUpdateDialog.isShowing()) {
            return;
        }
        if (activeDownloadHandle != null) {
            Toast.makeText(this, "Đang tải bản cập nhật...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isCheckingUpdate) {
            Toast.makeText(this, "Đang kiểm tra bản cập nhật...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NetworkUtils.isNetworkAvailable(this)) {
            Toast.makeText(this, "Không có kết nối mạng để kiểm tra cập nhật.", Toast.LENGTH_SHORT).show();
            return;
        }

        isCheckingUpdate = true;
        Toast.makeText(this, "Đang kiểm tra phiên bản mới trên GitHub...", Toast.LENGTH_SHORT).show();

        AppUpdateManager.getInstance().checkForUpdates(false, new AppUpdateManager.CheckCallback() {
            @Override
            public void onUpdateAvailable(ReleaseInfo release) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                updateOtaIndicator(true);
                showUpdateDialog(release);
            }

            @Override
            public void onUpToDate(String currentVersion, ReleaseInfo latestRelease) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                updateOtaIndicator(false);
                Toast.makeText(MainActivity.this,
                        "✅ Bạn đang dùng phiên bản mới nhất (v" + currentVersion + ").",
                        Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                Toast.makeText(MainActivity.this, "⚠️ " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateOtaIndicator(boolean hasNewVersion) {
        if (viewUpdateDot != null) {
            viewUpdateDot.setVisibility(hasNewVersion ? View.VISIBLE : View.GONE);
        }
        Fragment infoFrag = getSupportFragmentManager().findFragmentByTag(TAB_TAGS[3]);
        if (infoFrag instanceof InfoSettingsFragment) {
            ((InfoSettingsFragment) infoFrag).syncOtaStatusFromCache();
        }
    }

    private void showUpdateDialog(ReleaseInfo release) {
        if (activeUpdateDialog != null && activeUpdateDialog.isShowing()) {
            return;
        }
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_update, null);
        TextView tvTitle = view.findViewById(R.id.tvDialogUpdateTitle);
        TextView tvVersions = view.findViewById(R.id.tvDialogUpdateVersions);
        TextView tvApkSize = view.findViewById(R.id.tvDialogApkSize);
        TextView tvNotes = view.findViewById(R.id.tvDialogUpdateNotes);
        android.widget.ScrollView svNotes = view.findViewById(R.id.svUpdateNotes);
        LinearLayout layoutProgress = view.findViewById(R.id.layoutDownloadProgress);
        ProgressBar pbDownload = view.findViewById(R.id.pbUpdateDownload);
        TextView tvProgressStatus = view.findViewById(R.id.tvDownloadProgressStatus);
        TextView tvBrowserFallback = view.findViewById(R.id.tvDialogBrowserFallback);
        TextView btnLater = view.findViewById(R.id.btnDialogLater);
        TextView btnUpdateNow = view.findViewById(R.id.btnDialogUpdateNow);

        tvTitle.setText(!release.getTitle().isEmpty() ? release.getTitle() : "Có bản cập nhật mới!");
        tvVersions.setText("v" + BuildConfig.VERSION_NAME + "  →  v" + release.getVersionName());
        String sizeStr = VersionComparator.formatFileSize(release.getApkSizeBytes());
        if (!sizeStr.isEmpty()) {
            tvApkSize.setText(sizeStr);
            tvApkSize.setVisibility(View.VISIBLE);
        } else {
            tvApkSize.setVisibility(View.GONE);
        }

        String notes = release.getReleaseNotes().trim();
        tvNotes.setText(!notes.isEmpty() ? notes : "• Cải thiện hiệu năng, sửa lỗi và nâng cấp trải nghiệm.");

        // Cap release notes ScrollView height cleanly so action buttons are always visible on phone & TV
        int maxNotesHeightPx = (int) (148 * getResources().getDisplayMetrics().density);
        int screenHeightPx = getResources().getDisplayMetrics().heightPixels;
        int cappedPx = Math.min(maxNotesHeightPx, (int) (screenHeightPx * 0.28f));
        if (svNotes != null && cappedPx > 0) {
            android.view.ViewGroup.LayoutParams lp = svNotes.getLayoutParams();
            lp.height = cappedPx;
            svNotes.setLayoutParams(lp);
        }

        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Theme_KQBongDa_Dialog)
                .setView(view)
                .setCancelable(true)
                .create();
        activeUpdateDialog = dialog;

        tvBrowserFallback.setOnClickListener(v -> {
            String fallbackUrl = release.hasApkAsset()
                    ? release.getApkDownloadUrl()
                    : (!release.getHtmlUrl().isEmpty() ? release.getHtmlUrl() : AppUpdateManager.getRepoReleasesWebUrl());
            openUrlInBrowser(fallbackUrl);
        });

        btnLater.setOnClickListener(v -> {
            if (activeDownloadHandle != null) {
                activeDownloadHandle.cancel();
                activeDownloadHandle = null;
            }
            dialog.dismiss();
        });

        btnUpdateNow.setOnClickListener(v -> {
            if (!release.hasApkAsset()) {
                dialog.dismiss();
                openUrlInBrowser(!release.getHtmlUrl().isEmpty()
                        ? release.getHtmlUrl() : AppUpdateManager.getRepoReleasesWebUrl());
                return;
            }
            if (activeDownloadHandle != null) return;

            dialog.setCancelable(false);
            layoutProgress.setVisibility(View.VISIBLE);
            tvBrowserFallback.setVisibility(View.GONE);
            pbDownload.setIndeterminate(true);
            pbDownload.setProgress(0);
            tvProgressStatus.setText("Đang kết nối máy chủ GitHub...");
            btnUpdateNow.setEnabled(false);
            btnUpdateNow.setAlpha(0.6f);
            btnUpdateNow.setText("Đang tải...");
            btnLater.setText("Hủy tải");

            activeDownloadHandle = AppUpdateManager.getInstance().downloadApk(this, release,
                    new AppUpdateManager.DownloadCallback() {
                        @Override
                        public void onProgress(long downloadedBytes, long totalBytes, int percent) {
                            if (isFinishing() || isDestroyed()) return;
                            if (percent >= 0 && totalBytes > 0) {
                                pbDownload.setIndeterminate(false);
                                pbDownload.setProgress(percent);
                                tvProgressStatus.setText("Đang tải... "
                                        + VersionComparator.formatFileSize(downloadedBytes)
                                        + " / " + VersionComparator.formatFileSize(totalBytes)
                                        + " (" + percent + "%)");
                            } else if (downloadedBytes > 0) {
                                pbDownload.setIndeterminate(true);
                                tvProgressStatus.setText("Đang tải... "
                                        + VersionComparator.formatFileSize(downloadedBytes));
                            } else {
                                pbDownload.setIndeterminate(true);
                                tvProgressStatus.setText("Đang kết nối máy chủ GitHub...");
                            }
                        }

                        @Override
                        public void onComplete(File apkFile) {
                            activeDownloadHandle = null;
                            if (isFinishing() || isDestroyed()) return;
                            pendingInstallVersion = release.getVersionName();
                            dialog.dismiss();
                            requestInstallApk(apkFile);
                        }

                        @Override
                        public void onCancelled() {
                            activeDownloadHandle = null;
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(MainActivity.this, "Đã hủy tải bản cập nhật.", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String errorMessage) {
                            activeDownloadHandle = null;
                            if (isFinishing() || isDestroyed()) return;
                            dialog.setCancelable(true);
                            pbDownload.setIndeterminate(false);
                            btnUpdateNow.setEnabled(true);
                            btnUpdateNow.setAlpha(1f);
                            btnUpdateNow.setText("Thử tải lại");
                            btnLater.setText("Đóng");
                            tvProgressStatus.setText("⚠️ " + errorMessage);
                            tvBrowserFallback.setVisibility(View.VISIBLE);
                        }
                    });
        });

        dialog.setOnDismissListener(d -> {
            if (activeUpdateDialog == dialog) {
                activeUpdateDialog = null;
            }
            if (activeDownloadHandle != null) {
                activeDownloadHandle.cancel();
                activeDownloadHandle = null;
            }
        });

        dialog.show();
        btnUpdateNow.requestFocus();
    }

    private void requestInstallApk(File apkFile) {
        if (apkFile == null || !apkFile.exists()) {
            Toast.makeText(this, "Không tìm thấy tệp APK đã tải.", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !AppUpdateManager.canInstallPackages(this)) {
            pendingInstallApkFile = apkFile;
            AppUpdateManager.savePendingInstallApk(this, apkFile, pendingInstallVersion);
            new AlertDialog.Builder(this)
                    .setTitle("Cấp quyền cài đặt bản cập nhật")
                    .setMessage("Android yêu cầu cho phép \"KQ Bóng Đá\" cài ứng dụng từ nguồn này để hoàn tất tự cập nhật.")
                    .setPositiveButton("Mở Cài đặt", (d, w) -> launchUnknownSourcesSettings())
                    .setNegativeButton("Để sau", (d, w) -> {
                        pendingInstallApkFile = null;
                        AppUpdateManager.clearPendingInstallApk(this);
                    })
                    .show();
            return;
        }
        launchInstallerOrWarn(apkFile);
    }

    private void launchUnknownSourcesSettings() {
        try {
            unknownSourcesLauncher.launch(AppUpdateManager.buildUnknownSourcesSettingsIntent(this));
        } catch (Exception e) {
            try {
                unknownSourcesLauncher.launch(AppUpdateManager.buildGenericUnknownSourcesFallbackIntent());
            } catch (Exception e2) {
                Toast.makeText(this,
                        "Vui lòng vào Cài đặt > Ứng dụng > Quyền đặc biệt > Cài ứng dụng không rõ nguồn gốc để cấp quyền.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void launchInstallerOrWarn(File apkFile) {
        boolean launched = AppUpdateManager.launchApkInstaller(this, apkFile);
        if (!launched) {
            Toast.makeText(this,
                    "Không thể mở trình cài đặt APK. Bạn có thể tải trực tiếp từ GitHub Releases.",
                    Toast.LENGTH_LONG).show();
            openGithubReleasesPage();
        }
    }

    public void openGithubReleasesPage() {
        openUrlInBrowser(AppUpdateManager.getRepoReleasesWebUrl());
    }

    private void openUrlInBrowser(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Không thể mở trình duyệt.", Toast.LENGTH_SHORT).show();
        }
    }
}

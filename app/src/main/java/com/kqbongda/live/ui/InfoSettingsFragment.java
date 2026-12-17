package com.kqbongda.live.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.kqbongda.live.BuildConfig;
import com.kqbongda.live.MainActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.update.AppUpdateManager;
import com.kqbongda.live.update.ReleaseInfo;
import com.kqbongda.live.update.VersionComparator;
import com.kqbongda.live.util.AppSettings;
import com.kqbongda.live.util.GoalAlertMonitor;
import com.kqbongda.live.util.NotificationHelper;
import com.kqbongda.live.util.ResponseCache;

public class InfoSettingsFragment extends Fragment implements RefreshableTab {

    private TextView btnThemeDark, btnThemeLight, btnThemeSystem;
    private TextView btnLead15, btnLead30, btnLead60;
    private SwitchCompat switchGoalAlerts;
    private TextView btnClearCache;

    private TextView tvCurrentVersionInfo, tvUpdateStatusBadge, tvGithubRepoInfo;
    private TextView btnCheckUpdateCard, btnOpenGithubReleases, btnTestNotification, tvAppVersionFooter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_info_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        btnThemeDark = view.findViewById(R.id.btnThemeDark);
        btnThemeLight = view.findViewById(R.id.btnThemeLight);
        btnThemeSystem = view.findViewById(R.id.btnThemeSystem);
        btnLead15 = view.findViewById(R.id.btnLead15);
        btnLead30 = view.findViewById(R.id.btnLead30);
        btnLead60 = view.findViewById(R.id.btnLead60);
        switchGoalAlerts = view.findViewById(R.id.switchGoalAlerts);
        btnClearCache = view.findViewById(R.id.btnClearCache);

        tvCurrentVersionInfo = view.findViewById(R.id.tvCurrentVersionInfo);
        tvUpdateStatusBadge = view.findViewById(R.id.tvUpdateStatusBadge);
        tvGithubRepoInfo = view.findViewById(R.id.tvGithubRepoInfo);
        btnCheckUpdateCard = view.findViewById(R.id.btnCheckUpdateCard);
        btnOpenGithubReleases = view.findViewById(R.id.btnOpenGithubReleases);
        btnTestNotification = view.findViewById(R.id.btnTestNotification);
        tvAppVersionFooter = view.findViewById(R.id.tvAppVersionFooter);

        bindSettings();
        bindVersionAndOta();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateCacheSizeLabel();
        syncOtaStatusFromCache();
    }

    @Override
    public void refreshData(boolean forceRefresh) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).stopRefreshAnimation();
            ((MainActivity) getActivity()).checkForUpdatesManually();
        }
    }

    private void bindSettings() {
        highlightThemeButtons(AppSettings.getThemeMode(requireContext()));
        btnThemeDark.setOnClickListener(v -> applyThemeChoice(AppSettings.THEME_DARK));
        btnThemeLight.setOnClickListener(v -> applyThemeChoice(AppSettings.THEME_LIGHT));
        btnThemeSystem.setOnClickListener(v -> applyThemeChoice(AppSettings.THEME_SYSTEM));

        highlightLeadButtons(AppSettings.getReminderLeadMinutes(requireContext()));
        btnLead15.setOnClickListener(v -> applyLeadChoice(15));
        btnLead30.setOnClickListener(v -> applyLeadChoice(30));
        btnLead60.setOnClickListener(v -> applyLeadChoice(60));

        switchGoalAlerts.setChecked(AppSettings.isGoalAlertsEnabled(requireContext()));
        switchGoalAlerts.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppSettings.setGoalAlertsEnabled(requireContext(), isChecked);
            GoalAlertMonitor.syncBackgroundSchedule(requireContext());
            Toast.makeText(requireContext(),
                    isChecked ? "⚽ Đã bật cảnh báo bàn thắng cho CLB yêu thích!" : "Đã tắt cảnh báo bàn thắng trực tiếp.",
                    Toast.LENGTH_SHORT).show();
        });

        updateCacheSizeLabel();
        btnClearCache.setOnClickListener(v -> {
            ResponseCache.getInstance().clearAll();
            updateCacheSizeLabel();
            Toast.makeText(requireContext(), "🧹 Đã xóa bộ nhớ đệm Offline!", Toast.LENGTH_SHORT).show();
        });
    }

    private void applyThemeChoice(int mode) {
        int current = AppSettings.getThemeMode(requireContext());
        if (current == mode) return;
        highlightThemeButtons(mode);
        AppSettings.setThemeMode(requireContext(), mode);
    }

    private void applyLeadChoice(int minutes) {
        AppSettings.setReminderLeadMinutes(requireContext(), minutes);
        highlightLeadButtons(minutes);
        Toast.makeText(requireContext(),
                "🔔 Nhắc nhở mới sẽ báo trước " + minutes + " phút.",
                Toast.LENGTH_SHORT).show();
    }

    private void highlightThemeButtons(int mode) {
        styleSegment(btnThemeDark, mode == AppSettings.THEME_DARK);
        styleSegment(btnThemeLight, mode == AppSettings.THEME_LIGHT);
        styleSegment(btnThemeSystem, mode == AppSettings.THEME_SYSTEM);
    }

    private void highlightLeadButtons(int minutes) {
        styleSegment(btnLead15, minutes == 15);
        styleSegment(btnLead30, minutes == 30);
        styleSegment(btnLead60, minutes == 60);
    }

    private void styleSegment(TextView tv, boolean selected) {
        if (selected) {
            tv.setBackgroundResource(R.drawable.bg_league_chip_selected);
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_white));
        } else {
            tv.setBackground(null);
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        }
    }

    private void updateCacheSizeLabel() {
        long bytes = ResponseCache.getInstance().getDiskCacheSizeBytes();
        String size = VersionComparator.formatFileSize(bytes);
        btnClearCache.setText(size.isEmpty()
                ? "🧹 Xóa bộ nhớ đệm Offline (Trống)"
                : "🧹 Xóa bộ nhớ đệm Offline (" + size + ")");
    }

    private void bindVersionAndOta() {
        String verText = "v" + BuildConfig.VERSION_NAME + " (Build " + BuildConfig.VERSION_CODE + ")";
        tvCurrentVersionInfo.setText("Phiên bản hiện tại: " + verText);
        tvGithubRepoInfo.setText("Nguồn OTA: github.com/" + BuildConfig.GITHUB_OWNER + "/" + BuildConfig.GITHUB_REPO);
        tvAppVersionFooter.setText("Phiên bản: " + verText + " • Pro v2.0 • Giờ VN (GMT+7)");

        btnCheckUpdateCard.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).checkForUpdatesManually();
            }
        });
        btnOpenGithubReleases.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openGithubReleasesPage();
            }
        });
        btnTestNotification.setOnClickListener(v -> {
            if (!NotificationHelper.hasNotificationPermission(requireContext())) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).requestNotificationPermissionFromChild();
                }
                Toast.makeText(requireContext(),
                        "⚠️ Vui lòng cấp quyền Thông báo cho ứng dụng trước khi thử nghiệm.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            NotificationHelper.sendImmediateTestNotification(requireContext(), "Arsenal", "Chelsea", "23:30 (Hôm nay)");
            Toast.makeText(requireContext(),
                    "🔔 Đã gửi thông báo mẫu! Kéo thanh thông báo xuống để kiểm tra.",
                    Toast.LENGTH_LONG).show();
        });

        syncOtaStatusFromCache();
    }

    public void syncOtaStatusFromCache() {
        if (!isAdded() || tvUpdateStatusBadge == null || btnCheckUpdateCard == null) return;
        AppUpdateManager mgr = AppUpdateManager.getInstance();
        ReleaseInfo latest = mgr.getCachedLatestRelease();
        if (mgr.hasCachedNewerVersion() && latest != null) {
            tvUpdateStatusBadge.setText("Mới: v" + latest.getVersionName());
            tvUpdateStatusBadge.setBackgroundResource(R.drawable.bg_badge_live);
            btnCheckUpdateCard.setText("⬇️ Tải & Cập nhật lên v" + latest.getVersionName());
        } else {
            tvUpdateStatusBadge.setText("Mới nhất");
            tvUpdateStatusBadge.setBackgroundResource(R.drawable.bg_badge_upcoming);
            btnCheckUpdateCard.setText("🔄 Kiểm tra & Cập nhật ứng dụng");
        }
    }
}

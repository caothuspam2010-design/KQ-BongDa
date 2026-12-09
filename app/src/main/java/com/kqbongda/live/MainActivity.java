package com.kqbongda.live;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.kqbongda.live.adapter.DateStripAdapter;
import com.kqbongda.live.adapter.LeagueChipAdapter;
import com.kqbongda.live.adapter.MatchAdapter;
import com.kqbongda.live.adapter.StandingAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.data.MockDataRepository;
import com.kqbongda.live.model.DateItem;
import com.kqbongda.live.model.League;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.model.StandingItem;
import com.kqbongda.live.update.AppUpdateManager;
import com.kqbongda.live.update.ReleaseInfo;
import com.kqbongda.live.update.VersionComparator;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.NetworkUtils;
import com.kqbongda.live.util.NotificationHelper;
import com.kqbongda.live.util.TimeUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_LIVE = 1;
    private static final int FILTER_UPCOMING = 2;
    private static final int FILTER_FINISHED = 3;
    private static final int FILTER_FAV = 4;
    private static final int REQUEST_NOTIFICATION_PERMISSION = 101;

    private int currentTab = 0;
    private int currentStatusFilter = FILTER_ALL;

    // Leagues
    private List<League> leagueList;
    private League currentLeague;
    private League standingsLeague;
    private League scheduleLeague;

    // Lazy-load tracking to avoid unnecessary duplicate calls
    private String loadedStandingsLeagueId = null;
    private String loadedScheduleLeagueId = null;

    // Adapters
    private LeagueChipAdapter leagueChipAdapter;
    private DateStripAdapter dateStripAdapter;
    private MatchAdapter matchAdapter;
    private StandingAdapter standingAdapter;
    private LeagueChipAdapter standingsLeagueAdapter;
    private LeagueChipAdapter scheduleLeagueAdapter;
    private MatchAdapter scheduleMatchAdapter;

    // Top bar views
    private FrameLayout btnCheckUpdate;
    private View viewUpdateDot;
    private ImageView btnRefresh;

    // Views Tab 1
    private RecyclerView rvLeagueChips, rvDateStrip, rvMatches;
    private EditText etSearchMatches;
    private ImageView btnClearSearchMatches;
    private SwipeRefreshLayout swipeRefreshMatches;
    private ProgressBar pbLoadingMatches;
    private TextView tvEmptyMatches, tvEmptySub, btnViewUpcomingRound;
    private LinearLayout layoutEmptyMatches;
    private TextView tvDateBanner, tvLiveCount;
    private TextView chipFilterAll, chipFilterLive, chipFilterUpcoming, chipFilterFinished, chipFilterFav;

    // Views Tab 2: Standings
    private RecyclerView rvStandingsLeagueChips, rvStandings;
    private SwipeRefreshLayout swipeRefreshStandings;
    private ProgressBar pbLoadingStandings;
    private LinearLayout layoutEmptyStandings;
    private TextView tvEmptyStandings, tvStandingsHeader, tvStandingsSub, tvLegendText;

    // Views Tab 3: Schedule
    private RecyclerView rvScheduleLeagueChips, rvScheduleMatches;
    private EditText etSearchSchedule;
    private ImageView btnClearSearchSchedule;
    private SwipeRefreshLayout swipeRefreshSchedule;
    private ProgressBar pbLoadingSchedule;
    private LinearLayout layoutEmptySchedule;
    private TextView tvEmptySchedule, tvScheduleHeader, tvScheduleSub;

    // Views Tab 4: Info & Auto-Update
    private TextView tvCurrentVersionInfo, tvUpdateStatusBadge, tvGithubRepoInfo;
    private TextView btnCheckUpdateCard, btnOpenGithubReleases, btnTestNotification, tvAppVersionFooter;

    // Dates
    private List<DateItem> dateStripItems;
    private String lastTodayStr = TimeUtils.getVietnamTodayYYYYMMDD();
    private String selectedDate = lastTodayStr;

    // Tab Containers & Bottom Nav Items
    private LinearLayout tabContentMatches, tabContentStandings, tabContentSchedule;
    private ScrollView tabContentInfo;
    private LinearLayout navTabMatches, navTabStandings, navTabSchedule, navTabInfo;
    private FrameLayout navPillMatches, navPillStandings, navPillSchedule, navPillInfo;
    private ImageView ivNavMatches, ivNavStandings, ivNavSchedule, ivNavInfo;
    private TextView tvNavMatches, tvNavStandings, tvNavSchedule, tvNavInfo;

    // Data & Filtering State
    private final List<Match> allLoadedMatches = new ArrayList<>();
    private final List<Match> allLoadedScheduleMatches = new ArrayList<>();
    private String matchSearchQuery = "";
    private String scheduleSearchQuery = "";
    private boolean isViewingUpcomingRound = false;
    private boolean lastMatchesLoadError = false;

    // Request sequence tokens
    private int matchesRequestSeq = 0;
    private int standingsRequestSeq = 0;
    private int scheduleRequestSeq = 0;

    // OTA Update State
    private boolean isCheckingUpdate = false;
    private File pendingInstallApkFile = null;
    private AppUpdateManager.DownloadHandle activeDownloadHandle = null;

    private final ActivityResultLauncher<Intent> unknownSourcesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (pendingInstallApkFile != null && pendingInstallApkFile.exists()) {
                    if (AppUpdateManager.canInstallPackages(this)) {
                        File apk = pendingInstallApkFile;
                        pendingInstallApkFile = null;
                        launchInstallerOrWarn(apk);
                    } else {
                        Toast.makeText(this,
                                "Bạn chưa cấp quyền cài ứng dụng từ nguồn này.",
                                Toast.LENGTH_LONG).show();
                    }
                }
            });

    // Auto Refresh Handler (every 60 seconds for Matches tab)
    private final Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentTab == 0 && tabContentMatches.getVisibility() == View.VISIBLE) {
                if (isViewingUpcomingRound) {
                    loadUpcomingRound();
                } else {
                    loadMatches(currentLeague.getId(), selectedDate);
                }
            }
            autoRefreshHandler.postDelayed(this, 60000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        NotificationHelper.createNotificationChannel(this);
        NotificationHelper.rescheduleSavedReminders(this);
        requestNotificationPermission();

        initViews();
        setupLeagues();
        setupDateStrip();
        setupSearchBars();
        setupRecyclerViews();
        setupTabs();
        setupStatusFilterChips();
        bindVersionAndUpdateInfo();

        // Load only Tab 1 immediately; Tab 2 & Tab 3 load lazily when opened
        loadMatches(currentLeague.getId(), selectedDate);

        // Silent background GitHub release check on startup
        checkForUpdatesSilently();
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

    @Override
    protected void onResume() {
        super.onResume();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        autoRefreshHandler.postDelayed(autoRefreshRunnable, 60000);

        // Handle midnight rollover in GMT+7
        String currentToday = TimeUtils.getVietnamTodayYYYYMMDD();
        if (!currentToday.equals(lastTodayStr)) {
            boolean wasOnOldToday = lastTodayStr.equals(selectedDate);
            lastTodayStr = currentToday;
            if (wasOnOldToday) {
                selectedDate = currentToday;
            }
            setupDateStrip();
            if (wasOnOldToday && !isViewingUpcomingRound) {
                loadMatches(currentLeague.getId(), selectedDate);
            }
        }

        applyStatusFilter();
        applyScheduleSearchFilter();
    }

    @Override
    protected void onPause() {
        super.onPause();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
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
        // Top Bar
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate);
        viewUpdateDot = findViewById(R.id.viewUpdateDot);
        btnRefresh = findViewById(R.id.btnRefresh);

        // Tab 1 Views
        rvLeagueChips = findViewById(R.id.rvLeagueChips);
        rvDateStrip = findViewById(R.id.rvDateStrip);
        etSearchMatches = findViewById(R.id.etSearchMatches);
        btnClearSearchMatches = findViewById(R.id.btnClearSearchMatches);
        rvMatches = findViewById(R.id.rvMatches);
        swipeRefreshMatches = findViewById(R.id.swipeRefreshMatches);
        pbLoadingMatches = findViewById(R.id.pbLoadingMatches);

        layoutEmptyMatches = findViewById(R.id.layoutEmptyMatches);
        tvEmptyMatches = findViewById(R.id.tvEmptyMatches);
        tvEmptySub = findViewById(R.id.tvEmptySub);
        btnViewUpcomingRound = findViewById(R.id.btnViewUpcomingRound);
        tvDateBanner = findViewById(R.id.tvDateBanner);
        tvLiveCount = findViewById(R.id.tvLiveCount);

        chipFilterAll = findViewById(R.id.chipFilterAll);
        chipFilterLive = findViewById(R.id.chipFilterLive);
        chipFilterUpcoming = findViewById(R.id.chipFilterUpcoming);
        chipFilterFinished = findViewById(R.id.chipFilterFinished);
        chipFilterFav = findViewById(R.id.chipFilterFav);

        // Tab 2 Views
        rvStandingsLeagueChips = findViewById(R.id.rvStandingsLeagueChips);
        rvStandings = findViewById(R.id.rvStandings);
        swipeRefreshStandings = findViewById(R.id.swipeRefreshStandings);
        pbLoadingStandings = findViewById(R.id.pbLoadingStandings);
        layoutEmptyStandings = findViewById(R.id.layoutEmptyStandings);
        tvEmptyStandings = findViewById(R.id.tvEmptyStandings);
        tvStandingsHeader = findViewById(R.id.tvStandingsHeader);
        tvStandingsSub = findViewById(R.id.tvStandingsSub);
        tvLegendText = findViewById(R.id.tvLegendText);

        // Tab 3 Views
        rvScheduleLeagueChips = findViewById(R.id.rvScheduleLeagueChips);
        etSearchSchedule = findViewById(R.id.etSearchSchedule);
        btnClearSearchSchedule = findViewById(R.id.btnClearSearchSchedule);
        rvScheduleMatches = findViewById(R.id.rvScheduleMatches);
        swipeRefreshSchedule = findViewById(R.id.swipeRefreshSchedule);
        pbLoadingSchedule = findViewById(R.id.pbLoadingSchedule);
        layoutEmptySchedule = findViewById(R.id.layoutEmptySchedule);
        tvEmptySchedule = findViewById(R.id.tvEmptySchedule);
        tvScheduleHeader = findViewById(R.id.tvScheduleHeader);
        tvScheduleSub = findViewById(R.id.tvScheduleSub);

        // Tab 4 Views
        tvCurrentVersionInfo = findViewById(R.id.tvCurrentVersionInfo);
        tvUpdateStatusBadge = findViewById(R.id.tvUpdateStatusBadge);
        tvGithubRepoInfo = findViewById(R.id.tvGithubRepoInfo);
        btnCheckUpdateCard = findViewById(R.id.btnCheckUpdateCard);
        btnOpenGithubReleases = findViewById(R.id.btnOpenGithubReleases);
        btnTestNotification = findViewById(R.id.btnTestNotification);
        tvAppVersionFooter = findViewById(R.id.tvAppVersionFooter);

        // Tabs Containers & Bottom Nav
        tabContentMatches = findViewById(R.id.tabContentMatches);
        tabContentStandings = findViewById(R.id.tabContentStandings);
        tabContentSchedule = findViewById(R.id.tabContentSchedule);
        tabContentInfo = findViewById(R.id.tabContentInfo);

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

        // Style SwipeRefresh spinners
        styleSwipeRefresh(swipeRefreshMatches);
        styleSwipeRefresh(swipeRefreshStandings);
        styleSwipeRefresh(swipeRefreshSchedule);

        // Refresh button refreshes ONLY active tab
        btnRefresh.setOnClickListener(v -> {
            startRefreshAnimation();
            if (currentTab == 0) {
                if (isViewingUpcomingRound) {
                    loadUpcomingRound();
                } else {
                    loadMatches(currentLeague.getId(), selectedDate);
                }
            } else if (currentTab == 1) {
                loadStandings(standingsLeague.getId());
            } else if (currentTab == 2) {
                loadLeagueSchedule(scheduleLeague.getId());
            } else {
                btnRefresh.clearAnimation();
                checkForUpdatesManually();
            }
        });

        // Update buttons (Top bar & Tab 4)
        btnCheckUpdate.setOnClickListener(v -> checkForUpdatesManually());
        btnCheckUpdateCard.setOnClickListener(v -> checkForUpdatesManually());
        btnOpenGithubReleases.setOnClickListener(v -> openGithubReleasesPage());

        if (btnViewUpcomingRound != null) {
            btnViewUpcomingRound.setOnClickListener(v -> loadUpcomingRound());
        }

        if (btnTestNotification != null) {
            btnTestNotification.setOnClickListener(v -> {
                if (!NotificationHelper.hasNotificationPermission(this)) {
                    requestNotificationPermission();
                    Toast.makeText(this,
                            "⚠️ Vui lòng cấp quyền Thông báo cho ứng dụng trước khi thử nghiệm.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                NotificationHelper.sendImmediateTestNotification(this, "Arsenal", "Chelsea", "23:30 (Hôm nay)");
                Toast.makeText(this,
                        "🔔 Đã gửi thông báo mẫu! Kéo thanh thông báo xuống để kiểm tra.",
                        Toast.LENGTH_LONG).show();
            });
        }

        swipeRefreshMatches.setOnRefreshListener(() -> {
            if (isViewingUpcomingRound) {
                loadUpcomingRound();
            } else {
                loadMatches(currentLeague.getId(), selectedDate);
            }
        });
        swipeRefreshStandings.setOnRefreshListener(() -> loadStandings(standingsLeague.getId()));
        swipeRefreshSchedule.setOnRefreshListener(() -> loadLeagueSchedule(scheduleLeague.getId()));
    }

    private void styleSwipeRefresh(SwipeRefreshLayout srl) {
        if (srl == null) return;
        srl.setColorSchemeColors(ContextCompat.getColor(this, R.color.accent_green));
        srl.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(this, R.color.bg_card_elevated));
    }

    private void bindVersionAndUpdateInfo() {
        String verText = "v" + BuildConfig.VERSION_NAME + " (Build " + BuildConfig.VERSION_CODE + ")";
        if (tvCurrentVersionInfo != null) {
            tvCurrentVersionInfo.setText("Phiên bản hiện tại: " + verText);
        }
        if (tvGithubRepoInfo != null) {
            tvGithubRepoInfo.setText("Nguồn OTA: github.com/" + BuildConfig.GITHUB_OWNER + "/" + BuildConfig.GITHUB_REPO);
        }
        if (tvAppVersionFooter != null) {
            tvAppVersionFooter.setText("Phiên bản: " + verText + " • Sport Dark Pro • Giờ VN (GMT+7)");
        }
    }

    private void setupSearchBars() {
        etSearchMatches.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                matchSearchQuery = s != null ? s.toString().trim() : "";
                btnClearSearchMatches.setVisibility(matchSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyStatusFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        btnClearSearchMatches.setOnClickListener(v -> etSearchMatches.setText(""));

        etSearchSchedule.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleSearchQuery = s != null ? s.toString().trim() : "";
                btnClearSearchSchedule.setVisibility(scheduleSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyScheduleSearchFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        btnClearSearchSchedule.setOnClickListener(v -> etSearchSchedule.setText(""));
    }

    private void setupLeagues() {
        leagueList = MockDataRepository.getLeagues();
        currentLeague = leagueList.get(0);
        standingsLeague = leagueList.get(0);
        scheduleLeague = leagueList.get(0);

        // Tab 1 League Chips
        rvLeagueChips.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        leagueChipAdapter = new LeagueChipAdapter(leagueList, (league, position) -> {
            currentLeague = league;
            isViewingUpcomingRound = false;
            updateDateBannerFromSelected();
            loadMatches(currentLeague.getId(), selectedDate);
        });
        rvLeagueChips.setAdapter(leagueChipAdapter);

        // Tab 2 League Chips
        rvStandingsLeagueChips.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        standingsLeagueAdapter = new LeagueChipAdapter(leagueList, (league, position) -> {
            standingsLeague = league;
            updateStandingsHeader(standingsLeague);
            standingAdapter.setLeagueId(standingsLeague.getId());
            loadStandings(standingsLeague.getId());
        });
        rvStandingsLeagueChips.setAdapter(standingsLeagueAdapter);
        updateStandingsHeader(standingsLeague);

        // Tab 3 League Chips
        rvScheduleLeagueChips.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        scheduleLeagueAdapter = new LeagueChipAdapter(leagueList, (league, position) -> {
            scheduleLeague = league;
            loadLeagueSchedule(scheduleLeague.getId());
        });
        rvScheduleLeagueChips.setAdapter(scheduleLeagueAdapter);
    }

    private void updateStandingsHeader(League league) {
        if (tvStandingsHeader != null) {
            tvStandingsHeader.setText("🏆 Bảng Xếp Hạng " + league.getDisplayName());
        }
        if (tvLegendText != null) {
            String id = league.getId();
            if ("uefa.champions".equalsIgnoreCase(id) || "uefa.europa".equalsIgnoreCase(id)) {
                tvLegendText.setText("🟢 1-8: Vào thẳng vòng 1/8  •  🟡 9-24: Đá Play-off  •  🔴 25+: Bị loại");
            } else if ("ger.1".equalsIgnoreCase(id) || "fra.1".equalsIgnoreCase(id)) {
                tvLegendText.setText("🟢 Top 4: Cúp C1  •  🟡 5-6: Cúp C2  •  🔴 16-18: Xuống hạng / Play-off");
            } else if ("eng.fa".equalsIgnoreCase(id)) {
                tvLegendText.setText("ℹ️ Giải đấu loại trực tiếp — không chia bảng xếp hạng");
            } else {
                tvLegendText.setText("🟢 Top 4: Cúp C1  •  🟡 5-6: Cúp C2  •  🔴 Xuống hạng");
            }
        }
    }

    private void setupDateStrip() {
        dateStripItems = TimeUtils.generateDateStripList();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        rvDateStrip.setLayoutManager(layoutManager);

        dateStripAdapter = new DateStripAdapter(dateStripItems, (item, position) -> {
            selectedDate = item.getDateStr();
            isViewingUpcomingRound = false;
            updateDateBannerFromSelected();
            loadMatches(currentLeague.getId(), selectedDate);
        });

        rvDateStrip.setAdapter(dateStripAdapter);
        updateDateBannerFromSelected();

        int selectedPos = dateStripAdapter.getSelectedPosition();
        if (selectedPos >= 0) {
            rvDateStrip.scrollToPosition(selectedPos);
        }
    }

    private void updateDateBannerFromSelected() {
        if (tvDateBanner == null || dateStripItems == null) return;
        for (DateItem item : dateStripItems) {
            if (selectedDate != null && selectedDate.equals(item.getDateStr())) {
                if ("Hôm nay".equalsIgnoreCase(item.getDayLabel())) {
                    tvDateBanner.setText("Hôm nay • Lịch thi đấu theo Giờ Việt Nam (GMT+7)");
                } else {
                    tvDateBanner.setText(item.getFullLabel() + " (Giờ VN)");
                }
                return;
            }
        }
        tvDateBanner.setText("Hôm nay • Lịch thi đấu theo Giờ Việt Nam (GMT+7)");
    }

    private void setupStatusFilterChips() {
        chipFilterAll.setOnClickListener(v -> setStatusFilter(FILTER_ALL));
        chipFilterLive.setOnClickListener(v -> setStatusFilter(FILTER_LIVE));
        chipFilterUpcoming.setOnClickListener(v -> setStatusFilter(FILTER_UPCOMING));
        chipFilterFinished.setOnClickListener(v -> setStatusFilter(FILTER_FINISHED));
        chipFilterFav.setOnClickListener(v -> setStatusFilter(FILTER_FAV));
    }

    private void setStatusFilter(int filter) {
        currentStatusFilter = filter;
        TextView[] chips = {chipFilterAll, chipFilterLive, chipFilterUpcoming, chipFilterFinished, chipFilterFav};
        for (int i = 0; i < chips.length; i++) {
            if (i == filter) {
                chips[i].setBackgroundResource(R.drawable.bg_league_chip_selected);
                chips[i].setTextColor(ContextCompat.getColor(this, R.color.text_white));
            } else {
                chips[i].setBackgroundResource(R.drawable.bg_league_chip_unselected);
                chips[i].setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            }
        }
        applyStatusFilter();
    }

    private boolean matchesSearchQuery(Match m, String query) {
        if (query == null || query.isEmpty()) return true;
        String q = query.toLowerCase(Locale.ROOT);
        String home = m.getHomeTeamName() != null ? m.getHomeTeamName().toLowerCase(Locale.ROOT) : "";
        String away = m.getAwayTeamName() != null ? m.getAwayTeamName().toLowerCase(Locale.ROOT) : "";
        String hShort = m.getHomeTeamShortName() != null ? m.getHomeTeamShortName().toLowerCase(Locale.ROOT) : "";
        String aShort = m.getAwayTeamShortName() != null ? m.getAwayTeamShortName().toLowerCase(Locale.ROOT) : "";
        return home.contains(q) || away.contains(q) || hShort.contains(q) || aShort.contains(q);
    }

    private void applyStatusFilter() {
        FavoritesManager favMgr = FavoritesManager.getInstance(this);
        List<Match> filtered = new ArrayList<>();

        for (Match m : allLoadedMatches) {
            boolean isFav = favMgr.isFavorite(m.getHomeTeamName()) || favMgr.isFavorite(m.getAwayTeamName());
            m.setFavorite(isFav);

            if (!matchesSearchQuery(m, matchSearchQuery)) {
                continue;
            }

            if (currentStatusFilter == FILTER_ALL) {
                filtered.add(m);
            } else if (currentStatusFilter == FILTER_LIVE && m.isLive()) {
                filtered.add(m);
            } else if (currentStatusFilter == FILTER_UPCOMING && !m.isLive() && !m.isFinished() && !isPostponedOrCancelled(m)) {
                filtered.add(m);
            } else if (currentStatusFilter == FILTER_FINISHED && m.isFinished()) {
                filtered.add(m);
            } else if (currentStatusFilter == FILTER_FAV && isFav) {
                filtered.add(m);
            }
        }

        Collections.sort(filtered, (m1, m2) -> {
            if (m1.isFavorite() != m2.isFavorite()) {
                return m1.isFavorite() ? -1 : 1;
            }
            if (m1.isLive() != m2.isLive()) {
                return m1.isLive() ? -1 : 1;
            }
            return 0;
        });

        matchAdapter.setMatches(filtered);

        if (filtered.isEmpty()) {
            if (layoutEmptyMatches != null) {
                layoutEmptyMatches.setVisibility(View.VISIBLE);
                if (lastMatchesLoadError) {
                    boolean hasNetwork = NetworkUtils.isNetworkAvailable(this);
                    tvEmptyMatches.setText(hasNetwork
                            ? "Không thể tải dữ liệu từ máy chủ."
                            : "Không có kết nối mạng.");
                    tvEmptySub.setText(hasNetwork
                            ? "Vui lòng kéo xuống để thử lại sau ít phút."
                            : "Vui lòng bật Wi-Fi hoặc dữ liệu di động và kéo xuống để thử lại.");
                    btnViewUpcomingRound.setVisibility(View.GONE);
                } else if (!matchSearchQuery.isEmpty()) {
                    tvEmptyMatches.setText("Không tìm thấy CLB \"" + matchSearchQuery + "\".");
                    tvEmptySub.setText("Thử xóa từ khóa hoặc chuyển sang giải đấu khác.");
                    btnViewUpcomingRound.setVisibility(View.GONE);
                } else if (currentStatusFilter == FILTER_ALL) {
                    String todayStr = TimeUtils.getVietnamTodayYYYYMMDD();
                    String dateLabel = (selectedDate != null && selectedDate.equals(todayStr)) ? "Hôm nay" : "Ngày này";
                    tvEmptyMatches.setText(dateLabel + " giải đấu không có trận nào diễn ra.");
                    tvEmptySub.setText("Nhấn nút bên dưới để xem lịch thi đấu vòng tiếp theo.");
                    btnViewUpcomingRound.setVisibility(View.VISIBLE);
                } else {
                    tvEmptyMatches.setText("Không có trận đấu nào phù hợp bộ lọc.");
                    tvEmptySub.setText("Thử chọn bộ lọc \"Tất cả\" để xem toàn bộ trận đấu.");
                    btnViewUpcomingRound.setVisibility(View.GONE);
                }
            }
        } else if (layoutEmptyMatches != null) {
            layoutEmptyMatches.setVisibility(View.GONE);
        }
    }

    private void applyScheduleSearchFilter() {
        if (scheduleMatchAdapter == null) return;
        List<Match> filtered = new ArrayList<>();
        for (Match m : allLoadedScheduleMatches) {
            if (matchesSearchQuery(m, scheduleSearchQuery)) {
                filtered.add(m);
            }
        }
        scheduleMatchAdapter.setMatches(filtered);
        if (filtered.isEmpty() && loadedScheduleLeagueId != null && pbLoadingSchedule.getVisibility() != View.VISIBLE) {
            layoutEmptySchedule.setVisibility(View.VISIBLE);
            if (!scheduleSearchQuery.isEmpty()) {
                tvEmptySchedule.setText("Không tìm thấy lịch đấu cho CLB \"" + scheduleSearchQuery + "\".");
            }
        } else if (!filtered.isEmpty()) {
            layoutEmptySchedule.setVisibility(View.GONE);
        }
    }

    private void setupRecyclerViews() {
        rvMatches.setLayoutManager(new LinearLayoutManager(this));
        matchAdapter = new MatchAdapter(this::openMatchDetail);
        matchAdapter.setFavoriteListener((match, isNowFav) -> applyStatusFilter());
        rvMatches.setAdapter(matchAdapter);

        rvStandings.setLayoutManager(new LinearLayoutManager(this));
        standingAdapter = new StandingAdapter();
        standingAdapter.setLeagueId(standingsLeague.getId());
        rvStandings.setAdapter(standingAdapter);

        rvScheduleMatches.setLayoutManager(new LinearLayoutManager(this));
        scheduleMatchAdapter = new MatchAdapter(this::openMatchDetail);
        scheduleMatchAdapter.setFavoriteListener((match, isNowFav) -> {
            // Sync star icons across all rows of the same team in Tab 3 & Tab 1
            scheduleMatchAdapter.notifyDataSetChanged();
            applyStatusFilter();
        });
        rvScheduleMatches.setAdapter(scheduleMatchAdapter);
    }

    private void setupTabs() {
        navTabMatches.setOnClickListener(v -> switchTab(0));
        navTabStandings.setOnClickListener(v -> switchTab(1));
        navTabSchedule.setOnClickListener(v -> switchTab(2));
        navTabInfo.setOnClickListener(v -> switchTab(3));
    }

    private void switchTab(int tabIndex) {
        currentTab = tabIndex;
        rvLeagueChips.setVisibility(tabIndex == 0 ? View.VISIBLE : View.GONE);
        tabContentMatches.setVisibility(tabIndex == 0 ? View.VISIBLE : View.GONE);
        tabContentStandings.setVisibility(tabIndex == 1 ? View.VISIBLE : View.GONE);
        tabContentSchedule.setVisibility(tabIndex == 2 ? View.VISIBLE : View.GONE);
        tabContentInfo.setVisibility(tabIndex == 3 ? View.VISIBLE : View.GONE);

        int green = ContextCompat.getColor(this, R.color.accent_green);
        int muted = ContextCompat.getColor(this, R.color.text_muted);

        updateNavTabState(navPillMatches, ivNavMatches, tvNavMatches, tabIndex == 0, green, muted);
        updateNavTabState(navPillStandings, ivNavStandings, tvNavStandings, tabIndex == 1, green, muted);
        updateNavTabState(navPillSchedule, ivNavSchedule, tvNavSchedule, tabIndex == 2, green, muted);
        updateNavTabState(navPillInfo, ivNavInfo, tvNavInfo, tabIndex == 3, green, muted);

        if (tabIndex == 0) {
            applyStatusFilter();
        } else if (tabIndex == 1) {
            if (!standingsLeague.getId().equals(loadedStandingsLeagueId)) {
                loadStandings(standingsLeague.getId());
            }
        } else if (tabIndex == 2) {
            if (!scheduleLeague.getId().equals(loadedScheduleLeagueId)) {
                loadLeagueSchedule(scheduleLeague.getId());
            } else {
                scheduleMatchAdapter.notifyDataSetChanged();
            }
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

    private void updateLiveCountBadge(List<Match> matches) {
        if (tvLiveCount == null) return;
        int liveCount = 0;
        if (matches != null) {
            for (Match m : matches) {
                if (m.isLive()) liveCount++;
            }
        }
        if (liveCount > 0) {
            tvLiveCount.setText("🔴 " + liveCount + " Trực tiếp");
            tvLiveCount.setVisibility(View.VISIBLE);
        } else {
            tvLiveCount.setVisibility(View.GONE);
        }
    }

    private void loadMatches(String leagueId, String dateYYYYMMDD) {
        final int reqId = ++matchesRequestSeq;
        isViewingUpcomingRound = false;
        lastMatchesLoadError = false;
        pbLoadingMatches.setVisibility(View.VISIBLE);
        if (layoutEmptyMatches != null) layoutEmptyMatches.setVisibility(View.GONE);

        FootballApiClient.getInstance().fetchScoreboard(leagueId, dateYYYYMMDD,
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (isFinishing() || isDestroyed() || reqId != matchesRequestSeq) return;
                        lastMatchesLoadError = false;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedMatches.clear();
                        if (data != null && !data.isEmpty()) {
                            allLoadedMatches.addAll(data);
                        }
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (isFinishing() || isDestroyed() || reqId != matchesRequestSeq) return;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedMatches.clear();
                        if (fallbackData != null && !fallbackData.isEmpty()) {
                            allLoadedMatches.addAll(fallbackData);
                        }
                        lastMatchesLoadError = allLoadedMatches.isEmpty();
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }
                });
    }

    private void loadUpcomingRound() {
        final int reqId = ++matchesRequestSeq;
        isViewingUpcomingRound = true;
        lastMatchesLoadError = false;
        pbLoadingMatches.setVisibility(View.VISIBLE);
        if (layoutEmptyMatches != null) layoutEmptyMatches.setVisibility(View.GONE);
        tvDateBanner.setText("Đang tải lịch thi đấu vòng tiếp theo...");

        FootballApiClient.getInstance().fetchUpcomingRoundMatches(currentLeague.getId(),
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (isFinishing() || isDestroyed() || reqId != matchesRequestSeq) return;
                        lastMatchesLoadError = false;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedMatches.clear();
                        if (data != null && !data.isEmpty()) {
                            allLoadedMatches.addAll(data);
                            String firstMatchDate = data.get(0).getMatchDate();
                            tvDateBanner.setText("Lịch thi đấu vòng sắp tới"
                                    + (firstMatchDate != null ? " (" + firstMatchDate + ")" : "") + " (Giờ VN)");
                        } else {
                            tvDateBanner.setText("Chưa có lịch thi đấu mới cho giải này");
                        }
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (isFinishing() || isDestroyed() || reqId != matchesRequestSeq) return;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedMatches.clear();
                        if (fallbackData != null && !fallbackData.isEmpty()) {
                            allLoadedMatches.addAll(fallbackData);
                            tvDateBanner.setText("Lịch thi đấu vòng sắp tới (Giờ VN)");
                        } else {
                            tvDateBanner.setText("Không thể tải lịch thi đấu vòng tiếp theo");
                        }
                        lastMatchesLoadError = allLoadedMatches.isEmpty();
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }
                });
    }

    private void loadStandings(String leagueId) {
        final int reqId = ++standingsRequestSeq;
        if ("eng.fa".equalsIgnoreCase(leagueId)) {
            loadedStandingsLeagueId = leagueId;
            pbLoadingStandings.setVisibility(View.GONE);
            swipeRefreshStandings.setRefreshing(false);
            btnRefresh.clearAnimation();
            bindStandingsResult(leagueId, new ArrayList<>());
            return;
        }

        pbLoadingStandings.setVisibility(View.VISIBLE);
        if (layoutEmptyStandings != null) layoutEmptyStandings.setVisibility(View.GONE);

        FootballApiClient.getInstance().fetchStandings(leagueId,
                new FootballApiClient.OnDataCallback<List<StandingItem>>() {
                    @Override
                    public void onSuccess(List<StandingItem> data) {
                        if (isFinishing() || isDestroyed() || reqId != standingsRequestSeq) return;
                        loadedStandingsLeagueId = leagueId;
                        pbLoadingStandings.setVisibility(View.GONE);
                        swipeRefreshStandings.setRefreshing(false);
                        btnRefresh.clearAnimation();
                        bindStandingsResult(leagueId, data);
                    }

                    @Override
                    public void onError(String message, List<StandingItem> fallbackData) {
                        if (isFinishing() || isDestroyed() || reqId != standingsRequestSeq) return;
                        pbLoadingStandings.setVisibility(View.GONE);
                        swipeRefreshStandings.setRefreshing(false);
                        btnRefresh.clearAnimation();
                        bindStandingsResult(leagueId, fallbackData);
                    }
                });
    }

    private void bindStandingsResult(String leagueId, List<StandingItem> data) {
        if (data != null && !data.isEmpty()) {
            standingAdapter.setStandings(data);
            if (layoutEmptyStandings != null) layoutEmptyStandings.setVisibility(View.GONE);
        } else {
            standingAdapter.setStandings(new ArrayList<>());
            if (layoutEmptyStandings != null) layoutEmptyStandings.setVisibility(View.VISIBLE);
            if (tvEmptyStandings != null) {
                if ("eng.fa".equalsIgnoreCase(leagueId)) {
                    tvEmptyStandings.setText("Cúp FA thi đấu loại trực tiếp, không có bảng xếp hạng.");
                } else {
                    boolean hasNetwork = NetworkUtils.isNetworkAvailable(this);
                    tvEmptyStandings.setText(hasNetwork
                            ? "Đang cập nhật bảng xếp hạng..."
                            : "Không có kết nối mạng. Vui lòng kéo xuống để thử lại.");
                }
            }
        }
    }

    private void loadLeagueSchedule(String leagueId) {
        final int reqId = ++scheduleRequestSeq;
        pbLoadingSchedule.setVisibility(View.VISIBLE);
        if (layoutEmptySchedule != null) layoutEmptySchedule.setVisibility(View.GONE);
        if (tvScheduleHeader != null) {
            tvScheduleHeader.setText("📅 Lịch Thi Đấu " + scheduleLeague.getDisplayName() + " (Giờ VN)");
        }

        FootballApiClient.getInstance().fetchLeagueSchedule(leagueId,
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (isFinishing() || isDestroyed() || reqId != scheduleRequestSeq) return;
                        loadedScheduleLeagueId = leagueId;
                        pbLoadingSchedule.setVisibility(View.GONE);
                        swipeRefreshSchedule.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedScheduleMatches.clear();
                        if (data != null && !data.isEmpty()) {
                            allLoadedScheduleMatches.addAll(data);
                            if (tvScheduleSub != null) {
                                tvScheduleSub.setText("Đang có " + data.size()
                                        + " trận đấu sắp tới theo Giờ Việt Nam (GMT+7)");
                            }
                            applyScheduleSearchFilter();
                        } else {
                            scheduleMatchAdapter.setMatches(new ArrayList<>());
                            if (layoutEmptySchedule != null) layoutEmptySchedule.setVisibility(View.VISIBLE);
                            if (tvEmptySchedule != null) {
                                tvEmptySchedule.setText("Chưa có lịch thi đấu mới cho giải này.");
                            }
                            if (tvScheduleSub != null) {
                                tvScheduleSub.setText("Chưa có lịch thi đấu mới cho giải này");
                            }
                        }
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (isFinishing() || isDestroyed() || reqId != scheduleRequestSeq) return;
                        pbLoadingSchedule.setVisibility(View.GONE);
                        swipeRefreshSchedule.setRefreshing(false);
                        btnRefresh.clearAnimation();

                        allLoadedScheduleMatches.clear();
                        if (fallbackData != null && !fallbackData.isEmpty()) {
                            allLoadedScheduleMatches.addAll(fallbackData);
                            if (tvScheduleSub != null) {
                                tvScheduleSub.setText("Hiển thị " + fallbackData.size()
                                        + " trận đấu dự kiến (Giờ VN GMT+7)");
                            }
                            applyScheduleSearchFilter();
                        } else {
                            scheduleMatchAdapter.setMatches(new ArrayList<>());
                            if (layoutEmptySchedule != null) layoutEmptySchedule.setVisibility(View.VISIBLE);
                            if (tvEmptySchedule != null) {
                                boolean hasNetwork = NetworkUtils.isNetworkAvailable(MainActivity.this);
                                tvEmptySchedule.setText(hasNetwork
                                        ? "Không thể tải lịch thi đấu từ máy chủ. Kéo xuống để thử lại."
                                        : "Không có kết nối mạng. Bật Wi-Fi hoặc 4G/5G và thử lại.");
                            }
                            if (tvScheduleSub != null) {
                                tvScheduleSub.setText("Không thể tải lịch thi đấu cho giải này");
                            }
                        }
                    }
                });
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
                updateOtaStatusUi(release, true);
            }

            @Override
            public void onUpToDate(String currentVersion, ReleaseInfo latestRelease) {
                if (isFinishing() || isDestroyed()) return;
                updateOtaStatusUi(latestRelease, false);
            }

            @Override
            public void onError(String errorMessage) {
                // Silent check ignores transient network failures
            }
        });
    }

    private void checkForUpdatesManually() {
        if (isCheckingUpdate) {
            Toast.makeText(this, "Đang kiểm tra bản cập nhật...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NetworkUtils.isNetworkAvailable(this)) {
            Toast.makeText(this, "Không có kết nối mạng để kiểm tra cập nhật.", Toast.LENGTH_SHORT).show();
            return;
        }

        isCheckingUpdate = true;
        if (btnCheckUpdateCard != null) {
            btnCheckUpdateCard.setText("⏳ Đang kiểm tra trên GitHub...");
        }
        Toast.makeText(this, "Đang kiểm tra phiên bản mới trên GitHub...", Toast.LENGTH_SHORT).show();

        AppUpdateManager.getInstance().checkForUpdates(new AppUpdateManager.CheckCallback() {
            @Override
            public void onUpdateAvailable(ReleaseInfo release) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                if (btnCheckUpdateCard != null) {
                    btnCheckUpdateCard.setText("⬇️ Cập nhật ngay lên v" + release.getVersionName());
                }
                updateOtaStatusUi(release, true);
                showUpdateDialog(release);
            }

            @Override
            public void onUpToDate(String currentVersion, ReleaseInfo latestRelease) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                if (btnCheckUpdateCard != null) {
                    btnCheckUpdateCard.setText("🔄 Kiểm tra & Cập nhật ứng dụng");
                }
                updateOtaStatusUi(latestRelease, false);
                Toast.makeText(MainActivity.this,
                        "✅ Bạn đang dùng phiên bản mới nhất (v" + currentVersion + ").",
                        Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                isCheckingUpdate = false;
                if (btnCheckUpdateCard != null) {
                    btnCheckUpdateCard.setText("🔄 Kiểm tra & Cập nhật ứng dụng");
                }
                Toast.makeText(MainActivity.this, "⚠️ " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateOtaStatusUi(ReleaseInfo release, boolean hasNewVersion) {
        if (viewUpdateDot != null) {
            viewUpdateDot.setVisibility(hasNewVersion ? View.VISIBLE : View.GONE);
        }
        if (tvUpdateStatusBadge != null) {
            if (hasNewVersion && release != null) {
                tvUpdateStatusBadge.setText("Mới: v" + release.getVersionName());
                tvUpdateStatusBadge.setBackgroundResource(R.drawable.bg_badge_live);
            } else {
                tvUpdateStatusBadge.setText("Mới nhất");
                tvUpdateStatusBadge.setBackgroundResource(R.drawable.bg_badge_upcoming);
            }
        }
        if (btnCheckUpdateCard != null && hasNewVersion && release != null) {
            btnCheckUpdateCard.setText("⬇️ Tải & Cập nhật lên v" + release.getVersionName());
        }
    }

    private void showUpdateDialog(ReleaseInfo release) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_update, null);
        TextView tvTitle = view.findViewById(R.id.tvDialogUpdateTitle);
        TextView tvVersions = view.findViewById(R.id.tvDialogUpdateVersions);
        TextView tvApkSize = view.findViewById(R.id.tvDialogApkSize);
        TextView tvNotes = view.findViewById(R.id.tvDialogUpdateNotes);
        LinearLayout layoutProgress = view.findViewById(R.id.layoutDownloadProgress);
        ProgressBar pbDownload = view.findViewById(R.id.pbUpdateDownload);
        TextView tvProgressStatus = view.findViewById(R.id.tvDownloadProgressStatus);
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

        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Theme_KQBongDa_Dialog)
                .setView(view)
                .setCancelable(true)
                .create();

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

            if (activeDownloadHandle != null) {
                return;
            }

            dialog.setCancelable(false);
            layoutProgress.setVisibility(View.VISIBLE);
            pbDownload.setIndeterminate(release.getApkSizeBytes() <= 0);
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
                            if (percent >= 0) {
                                pbDownload.setIndeterminate(false);
                                pbDownload.setProgress(percent);
                                tvProgressStatus.setText("Đang tải... "
                                        + VersionComparator.formatFileSize(downloadedBytes)
                                        + " / " + VersionComparator.formatFileSize(totalBytes)
                                        + " (" + percent + "%)");
                            } else {
                                pbDownload.setIndeterminate(true);
                                tvProgressStatus.setText("Đang tải... "
                                        + VersionComparator.formatFileSize(downloadedBytes));
                            }
                        }

                        @Override
                        public void onComplete(File apkFile) {
                            activeDownloadHandle = null;
                            if (isFinishing() || isDestroyed()) return;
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
                            btnUpdateNow.setEnabled(true);
                            btnUpdateNow.setAlpha(1f);
                            btnUpdateNow.setText("Thử tải lại");
                            btnLater.setText("Đóng");
                            tvProgressStatus.setText("⚠️ " + errorMessage);
                        }
                    });
        });

        dialog.setOnDismissListener(d -> {
            if (activeDownloadHandle != null) {
                activeDownloadHandle.cancel();
                activeDownloadHandle = null;
            }
        });

        dialog.show();
    }

    private void requestInstallApk(File apkFile) {
        if (apkFile == null || !apkFile.exists()) {
            Toast.makeText(this, "Không tìm thấy tệp APK đã tải.", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !AppUpdateManager.canInstallPackages(this)) {
            pendingInstallApkFile = apkFile;
            new AlertDialog.Builder(this)
                    .setTitle("Cấp quyền cài đặt bản cập nhật")
                    .setMessage("Android yêu cầu cho phép \"KQ Bóng Đá\" cài ứng dụng từ nguồn này để hoàn tất tự cập nhật.")
                    .setPositiveButton("Mở Cài đặt", (d, w) ->
                            unknownSourcesLauncher.launch(AppUpdateManager.buildUnknownSourcesSettingsIntent(this)))
                    .setNegativeButton("Để sau", null)
                    .show();
            return;
        }
        launchInstallerOrWarn(apkFile);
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

    private void openGithubReleasesPage() {
        openUrlInBrowser(AppUpdateManager.getRepoReleasesWebUrl());
    }

    private void openUrlInBrowser(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Không thể mở trình duyệt.", Toast.LENGTH_SHORT).show();
        }
    }

    private void openMatchDetail(Match match) {
        Intent intent = new Intent(this, MatchDetailActivity.class);
        intent.putExtra(MatchDetailActivity.EXTRA_MATCH, match);
        startActivity(intent);
    }

    private static boolean isPostponedOrCancelled(Match match) {
        if (match == null || match.isLive() || match.isFinished()) return false;
        String detail = match.getStatusDetail() != null ? match.getStatusDetail().trim() : "";
        return "HOÃN".equalsIgnoreCase(detail) || "HỦY".equalsIgnoreCase(detail);
    }

    private void startRefreshAnimation() {
        RotateAnimation rotate = new RotateAnimation(0, 360,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        rotate.setDuration(700);
        rotate.setRepeatCount(Animation.INFINITE);
        btnRefresh.startAnimation(rotate);
    }
}

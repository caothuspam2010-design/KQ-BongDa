package com.kqbongda.live;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.kqbongda.live.adapter.LineupPlayerAdapter;
import com.kqbongda.live.adapter.MatchEventAdapter;
import com.kqbongda.live.adapter.MatchStatAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.model.TeamFormMatch;
import com.kqbongda.live.model.TeamLineup;
import com.kqbongda.live.ui.view.PitchLineupView;
import com.kqbongda.live.util.AppSettings;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.MatchShareFormatter;
import com.kqbongda.live.util.NotificationHelper;
import com.kqbongda.live.util.TimeUtils;

import java.util.List;
import java.util.Locale;

public class MatchDetailActivity extends AppCompatActivity {

    public static final String EXTRA_MATCH = "extra_match";
    private static final String KEY_SELECTED_TAB = "selected_detail_tab";
    private static final String KEY_LINEUP_SIDE = "selected_lineup_side";
    private static final long LIVE_REFRESH_INTERVAL_MS = 30_000L;

    private ImageView btnBack, btnDetailShare, btnDetailFavorite, btnDetailReminder;
    private ImageView imgDetailHomeLogo, imgDetailAwayLogo;
    private LinearLayout layoutDetailHomeTeam, layoutDetailAwayTeam;
    private TextView tvDetailLeague, tvDetailVnTime, tvDetailStatus, tvDetailHomeName, tvDetailAwayName;
    private TextView tvDetailScore, tvDetailTime, tvDetailVenue, tvNoEvents, tvNoStats, tvNoLineups;
    private TextView tvDetailHomeScorers, tvDetailAwayScorers;
    private TextView tvStatsHomeLabel, tvStatsAwayLabel;
    private TextView btnTabTimeline, btnTabLineups, btnTabStats;
    private TextView btnLineupHome, btnLineupAway, tvLineupFormation, tvSubsHeader;
    private TextView tvFormHomeTitle, tvFormAwayTitle;
    private LinearLayout layoutDetailScoreboard, layoutDetailGoalScorers;
    private LinearLayout cardEventsContainer, cardLineupsContainer, cardStatsContainer;
    private LinearLayout layoutLineupContent, cardFormComparison, layoutFormHomeItems, layoutFormAwayItems;
    private PitchLineupView pitchLineupView;
    private SwipeRefreshLayout swipeRefreshDetail;

    private RecyclerView rvEvents, rvLineupSubs, rvStats;
    private MatchEventAdapter eventAdapter;
    private LineupPlayerAdapter subsAdapter;
    private MatchStatAdapter statAdapter;

    private Match currentMatch;
    private int selectedTab = 0; // 0 = Timeline, 1 = Lineups, 2 = Stats
    private int selectedLineupSide = 0; // 0 = Home, 1 = Away

    private final Handler liveRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable liveRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentMatch != null && currentMatch.isLive() && !isFinishing() && !isDestroyed()) {
                loadEventDetails(currentMatch, true);
                liveRefreshHandler.postDelayed(this, LIVE_REFRESH_INTERVAL_MS);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match_detail);

        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, 0);
            selectedLineupSide = savedInstanceState.getInt(KEY_LINEUP_SIDE, 0);
        }

        initViews();

        currentMatch = getMatchFromIntent();
        if (currentMatch != null) {
            showTab(selectedTab);
            bindMatchData(currentMatch);
            loadEventDetails(currentMatch, false);
        } else {
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        scheduleLiveAutoRefreshIfNeeded();
    }

    @Override
    protected void onPause() {
        super.onPause();
        liveRefreshHandler.removeCallbacks(liveRefreshRunnable);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, selectedTab);
        outState.putInt(KEY_LINEUP_SIDE, selectedLineupSide);
    }

    private void scheduleLiveAutoRefreshIfNeeded() {
        liveRefreshHandler.removeCallbacks(liveRefreshRunnable);
        if (currentMatch != null && currentMatch.isLive()) {
            liveRefreshHandler.postDelayed(liveRefreshRunnable, LIVE_REFRESH_INTERVAL_MS);
        }
    }

    @SuppressWarnings("deprecation")
    private Match getMatchFromIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return getIntent().getSerializableExtra(EXTRA_MATCH, Match.class);
        }
        return (Match) getIntent().getSerializableExtra(EXTRA_MATCH);
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnDetailShare = findViewById(R.id.btnDetailShare);
        btnDetailFavorite = findViewById(R.id.btnDetailFavorite);
        btnDetailReminder = findViewById(R.id.btnDetailReminder);
        swipeRefreshDetail = findViewById(R.id.swipeRefreshDetail);

        layoutDetailScoreboard = findViewById(R.id.layoutDetailScoreboard);
        layoutDetailHomeTeam = findViewById(R.id.layoutDetailHomeTeam);
        layoutDetailAwayTeam = findViewById(R.id.layoutDetailAwayTeam);
        layoutDetailGoalScorers = findViewById(R.id.layoutDetailGoalScorers);
        tvDetailHomeScorers = findViewById(R.id.tvDetailHomeScorers);
        tvDetailAwayScorers = findViewById(R.id.tvDetailAwayScorers);
        imgDetailHomeLogo = findViewById(R.id.imgDetailHomeLogo);
        imgDetailAwayLogo = findViewById(R.id.imgDetailAwayLogo);
        tvDetailLeague = findViewById(R.id.tvDetailLeague);
        tvDetailVnTime = findViewById(R.id.tvDetailVnTime);
        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        tvDetailHomeName = findViewById(R.id.tvDetailHomeName);
        tvDetailAwayName = findViewById(R.id.tvDetailAwayName);
        tvDetailScore = findViewById(R.id.tvDetailScore);
        tvDetailTime = findViewById(R.id.tvDetailTime);
        tvDetailVenue = findViewById(R.id.tvDetailVenue);
        tvNoEvents = findViewById(R.id.tvNoEvents);
        tvNoLineups = findViewById(R.id.tvNoLineups);
        tvNoStats = findViewById(R.id.tvNoStats);
        tvStatsHomeLabel = findViewById(R.id.tvStatsHomeLabel);
        tvStatsAwayLabel = findViewById(R.id.tvStatsAwayLabel);

        btnTabTimeline = findViewById(R.id.btnTabTimeline);
        btnTabLineups = findViewById(R.id.btnTabLineups);
        btnTabStats = findViewById(R.id.btnTabStats);
        cardEventsContainer = findViewById(R.id.cardEventsContainer);
        cardLineupsContainer = findViewById(R.id.cardLineupsContainer);
        cardStatsContainer = findViewById(R.id.cardStatsContainer);

        layoutLineupContent = findViewById(R.id.layoutLineupContent);
        btnLineupHome = findViewById(R.id.btnLineupHome);
        btnLineupAway = findViewById(R.id.btnLineupAway);
        tvLineupFormation = findViewById(R.id.tvLineupFormation);
        tvSubsHeader = findViewById(R.id.tvSubsHeader);
        pitchLineupView = findViewById(R.id.pitchLineupView);

        cardFormComparison = findViewById(R.id.cardFormComparison);
        tvFormHomeTitle = findViewById(R.id.tvFormHomeTitle);
        tvFormAwayTitle = findViewById(R.id.tvFormAwayTitle);
        layoutFormHomeItems = findViewById(R.id.layoutFormHomeItems);
        layoutFormAwayItems = findViewById(R.id.layoutFormAwayItems);

        swipeRefreshDetail.setColorSchemeColors(ContextCompat.getColor(this, R.color.accent_green));
        swipeRefreshDetail.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(this, R.color.bg_card_elevated));
        swipeRefreshDetail.setOnRefreshListener(() -> {
            if (currentMatch != null) {
                loadEventDetails(currentMatch, true);
            } else {
                swipeRefreshDetail.setRefreshing(false);
            }
        });

        rvEvents = findViewById(R.id.rvEvents);
        rvEvents.setLayoutManager(new LinearLayoutManager(this));
        eventAdapter = new MatchEventAdapter();
        rvEvents.setAdapter(eventAdapter);

        rvLineupSubs = findViewById(R.id.rvLineupSubs);
        rvLineupSubs.setLayoutManager(new LinearLayoutManager(this));
        subsAdapter = new LineupPlayerAdapter();
        rvLineupSubs.setAdapter(subsAdapter);

        rvStats = findViewById(R.id.rvStats);
        rvStats.setLayoutManager(new LinearLayoutManager(this));
        statAdapter = new MatchStatAdapter();
        rvStats.setAdapter(statAdapter);

        btnBack.setOnClickListener(v -> finish());
        btnTabTimeline.setOnClickListener(v -> showTab(0));
        btnTabLineups.setOnClickListener(v -> showTab(1));
        btnTabStats.setOnClickListener(v -> showTab(2));

        btnLineupHome.setOnClickListener(v -> selectLineupSide(0));
        btnLineupAway.setOnClickListener(v -> selectLineupSide(1));

        btnDetailShare.setOnClickListener(v -> {
            if (currentMatch == null) return;
            String shareText = MatchShareFormatter.formatShareText(currentMatch);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, "KQ Bóng Đá: "
                    + currentMatch.getHomeTeamName() + " vs " + currentMatch.getAwayTeamName());
            send.putExtra(Intent.EXTRA_TEXT, shareText);
            startActivity(Intent.createChooser(send, "Chia sẻ trận đấu"));
        });
    }

    private void showTab(int tab) {
        selectedTab = tab;
        TextView[] buttons = {btnTabTimeline, btnTabLineups, btnTabStats};
        for (int i = 0; i < buttons.length; i++) {
            if (i == tab) {
                buttons[i].setBackgroundResource(R.drawable.bg_league_chip_selected);
                buttons[i].setTextColor(ContextCompat.getColor(this, R.color.text_white));
            } else {
                buttons[i].setBackground(null);
                buttons[i].setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            }
        }
        cardEventsContainer.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        cardLineupsContainer.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        cardStatsContainer.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
    }

    private void selectLineupSide(int side) {
        selectedLineupSide = side;
        if (currentMatch == null) return;
        renderLineups(currentMatch);
    }

    private void bindMatchData(Match match) {
        tvDetailLeague.setText(match.getLeagueName() != null && !match.getLeagueName().isEmpty()
                ? match.getLeagueName() : "Bóng Đá");
        String homeName = match.getHomeTeamName() != null ? match.getHomeTeamName() : "Đội nhà";
        String awayName = match.getAwayTeamName() != null ? match.getAwayTeamName() : "Đội khách";
        tvDetailHomeName.setText(homeName);
        tvDetailAwayName.setText(awayName);

        if (tvStatsHomeLabel != null) tvStatsHomeLabel.setText("● " + homeName);
        if (tvStatsAwayLabel != null) tvStatsAwayLabel.setText(awayName + " ●");

        layoutDetailHomeTeam.setOnClickListener(v -> {
            if (!match.getHomeTeamId().isEmpty()) {
                TeamDetailActivity.start(this, match.getLeagueId(), match.getLeagueName(),
                        match.getHomeTeamId(), homeName, match.getHomeTeamLogo());
            }
        });
        layoutDetailAwayTeam.setOnClickListener(v -> {
            if (!match.getAwayTeamId().isEmpty()) {
                TeamDetailActivity.start(this, match.getLeagueId(), match.getLeagueName(),
                        match.getAwayTeamId(), awayName, match.getAwayTeamLogo());
            }
        });

        // Vietnam Time Kickoff
        if (match.getRawDateIso() != null && !match.getRawDateIso().isEmpty()) {
            tvDetailVnTime.setText(TimeUtils.formatIsoToVietnamFull(match.getRawDateIso()));
        } else if (match.getMatchDate() != null) {
            tvDetailVnTime.setText(match.getMatchDate());
        } else {
            tvDetailVnTime.setText("Lịch thi đấu theo Giờ Việt Nam (GMT+7)");
        }

        String statusDetail = match.getStatusDetail() != null ? match.getStatusDetail().trim() : "";
        boolean isHalftime = match.isLive() && "HT".equalsIgnoreCase(statusDetail);
        boolean isPostponedOrCancelled = !match.isLive() && !match.isFinished()
                && ("HOÃN".equalsIgnoreCase(statusDetail) || "HỦY".equalsIgnoreCase(statusDetail));

        layoutDetailScoreboard.setBackgroundResource(match.isLive()
                ? R.drawable.bg_match_card_live : R.drawable.bg_match_card);
        tvDetailScore.setBackgroundResource(match.isLive()
                ? R.drawable.bg_score_pill_live : R.drawable.bg_score_pill);

        tvDetailStatus.clearAnimation();
        if (isHalftime) {
            tvDetailStatus.setText("⏸️ NGHỈ GIỮA HIỆP");
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_halftime);
            tvDetailTime.setText("HT");
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.accent_amber));
        } else if (match.isLive()) {
            tvDetailStatus.setText("🔴 TRỰC TIẾP • Tự cập nhật 30s");
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_live);
            tvDetailTime.setText(!statusDetail.isEmpty() ? statusDetail : "LIVE");
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
            startLivePulseAnimation(tvDetailStatus);
        } else if (match.isFinished()) {
            boolean isAet = "AET".equalsIgnoreCase(statusDetail);
            boolean isPen = "PEN".equalsIgnoreCase(statusDetail);
            tvDetailStatus.setText(isPen ? "KẾT THÚC (PEN)" : (isAet ? "KẾT THÚC (AET)" : "KẾT THÚC (FT)"));
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_ft);
            tvDetailTime.setText(isPen ? "PEN" : (isAet ? "AET" : "FT"));
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else if (isPostponedOrCancelled) {
            String badgeText = statusDetail.toUpperCase(Locale.ROOT);
            tvDetailStatus.setText(badgeText);
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_ft);
            tvDetailTime.setText(badgeText);
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else {
            String kickoff = match.getKickoffTimeVn() != null ? match.getKickoffTimeVn() : "Sắp đá";
            tvDetailStatus.setText("⏰ " + kickoff);
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_upcoming);
            tvDetailTime.setText(!statusDetail.isEmpty() ? statusDetail : "--:--");
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.text_green));
        }

        if (match.isLive() || match.isFinished()) {
            tvDetailScore.setText(match.getHomeScore() + " - " + match.getAwayScore());
            tvDetailScore.setTextColor(ContextCompat.getColor(this, R.color.text_white));
        } else {
            tvDetailScore.setText("VS");
            tvDetailScore.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }

        tvDetailVenue.setText(match.getVenue() != null && !match.getVenue().isEmpty()
                ? match.getVenue() : "Sân vận động chính thức");

        if (match.getHomeTeamLogo() != null && !match.getHomeTeamLogo().isEmpty()) {
            Glide.with(this).load(match.getHomeTeamLogo())
                    .placeholder(R.drawable.ic_soccer).error(R.drawable.ic_soccer).into(imgDetailHomeLogo);
        } else {
            imgDetailHomeLogo.setImageResource(R.drawable.ic_soccer);
        }

        if (match.getAwayTeamLogo() != null && !match.getAwayTeamLogo().isEmpty()) {
            Glide.with(this).load(match.getAwayTeamLogo())
                    .placeholder(R.drawable.ic_soccer).error(R.drawable.ic_soccer).into(imgDetailAwayLogo);
        } else {
            imgDetailAwayLogo.setImageResource(R.drawable.ic_soccer);
        }

        // Per-Team Goal Scorers
        String homeScorers = match.getHomeGoalScorers().trim();
        String awayScorers = match.getAwayGoalScorers().trim();
        if (!homeScorers.isEmpty() || !awayScorers.isEmpty()) {
            layoutDetailGoalScorers.setVisibility(View.VISIBLE);
            tvDetailHomeScorers.setText(homeScorers);
            tvDetailAwayScorers.setText(awayScorers);
        } else {
            layoutDetailGoalScorers.setVisibility(View.GONE);
        }

        bindHeaderActions(match, homeName, awayName, isPostponedOrCancelled);

        // Events
        eventAdapter.setTeamNames(homeName, match.getHomeTeamShortName(), awayName, match.getAwayTeamShortName());
        if (match.getEvents() != null && !match.getEvents().isEmpty()) {
            eventAdapter.setEvents(match.getEvents());
            tvNoEvents.setVisibility(View.GONE);
            rvEvents.setVisibility(View.VISIBLE);
        } else {
            tvNoEvents.setVisibility(View.VISIBLE);
            rvEvents.setVisibility(View.GONE);
        }

        // Recent 5-match Form Comparison
        renderFormComparison(match, homeName, awayName);

        // Tactical Lineups
        renderLineups(match);

        // Stats
        if (match.getStatistics() != null && !match.getStatistics().isEmpty()) {
            statAdapter.setStats(match.getStatistics());
            tvNoStats.setVisibility(View.GONE);
            rvStats.setVisibility(View.VISIBLE);
        } else {
            tvNoStats.setVisibility(View.VISIBLE);
            rvStats.setVisibility(View.GONE);
        }

        scheduleLiveAutoRefreshIfNeeded();
    }

    private void startLivePulseAnimation(View view) {
        AlphaAnimation pulse = new AlphaAnimation(1.0f, 0.55f);
        pulse.setDuration(850);
        pulse.setRepeatMode(Animation.REVERSE);
        pulse.setRepeatCount(Animation.INFINITE);
        view.startAnimation(pulse);
    }

    private void renderLineups(Match match) {
        TeamLineup home = match.getHomeLineup();
        TeamLineup away = match.getAwayLineup();
        boolean hasHome = home != null && home.hasStarters();
        boolean hasAway = away != null && away.hasStarters();

        if (!hasHome && !hasAway) {
            layoutLineupContent.setVisibility(View.GONE);
            tvNoLineups.setVisibility(View.VISIBLE);
            return;
        }

        layoutLineupContent.setVisibility(View.VISIBLE);
        tvNoLineups.setVisibility(View.GONE);

        String homeShort = match.getHomeTeamShortName() != null && !match.getHomeTeamShortName().isEmpty()
                ? match.getHomeTeamShortName() : match.getHomeTeamName();
        String awayShort = match.getAwayTeamShortName() != null && !match.getAwayTeamShortName().isEmpty()
                ? match.getAwayTeamShortName() : match.getAwayTeamName();

        btnLineupHome.setText(homeShort + (hasHome && !home.getFormation().isEmpty() ? " (" + home.getFormation() + ")" : ""));
        btnLineupAway.setText(awayShort + (hasAway && !away.getFormation().isEmpty() ? " (" + away.getFormation() + ")" : ""));

        if (selectedLineupSide == 0 && !hasHome) selectedLineupSide = 1;
        if (selectedLineupSide == 1 && !hasAway) selectedLineupSide = 0;

        if (selectedLineupSide == 0) {
            btnLineupHome.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnLineupHome.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            btnLineupAway.setBackground(null);
            btnLineupAway.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else {
            btnLineupAway.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnLineupAway.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            btnLineupHome.setBackground(null);
            btnLineupHome.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }

        TeamLineup active = (selectedLineupSide == 0) ? home : away;
        if (active == null) return;

        tvLineupFormation.setText(!active.getFormation().isEmpty()
                ? ("Sơ đồ chiến thuật: " + active.getFormation())
                : "Đội hình xuất phát (11 cầu thủ)");
        pitchLineupView.setTeamLineup(active);

        if (!active.getSubstitutes().isEmpty()) {
            tvSubsHeader.setVisibility(View.VISIBLE);
            rvLineupSubs.setVisibility(View.VISIBLE);
            subsAdapter.setPlayers(active.getSubstitutes());
        } else {
            tvSubsHeader.setVisibility(View.GONE);
            rvLineupSubs.setVisibility(View.GONE);
        }
    }

    private void renderFormComparison(Match match, String homeName, String awayName) {
        List<TeamFormMatch> homeForm = match.getHomeLastFive();
        List<TeamFormMatch> awayForm = match.getAwayLastFive();
        if (homeForm.isEmpty() && awayForm.isEmpty()) {
            cardFormComparison.setVisibility(View.GONE);
            return;
        }
        cardFormComparison.setVisibility(View.VISIBLE);
        tvFormHomeTitle.setText("● " + homeName);
        tvFormAwayTitle.setText("● " + awayName);
        populateFormRows(layoutFormHomeItems, homeForm);
        populateFormRows(layoutFormAwayItems, awayForm);
    }

    private void populateFormRows(LinearLayout container, List<TeamFormMatch> items) {
        container.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        for (TeamFormMatch fm : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, (int) (4 * d), 0, (int) (4 * d));

            TextView badge = new TextView(this);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams((int) (22 * d), (int) (22 * d));
            bp.setMarginEnd((int) (8 * d));
            badge.setLayoutParams(bp);
            badge.setGravity(Gravity.CENTER);
            badge.setTextSize(10.5f);
            badge.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            String res = fm.getResult();
            if ("W".equalsIgnoreCase(res)) {
                badge.setText("T");
                badge.setBackgroundResource(R.drawable.bg_form_win);
            } else if ("D".equalsIgnoreCase(res)) {
                badge.setText("H");
                badge.setBackgroundResource(R.drawable.bg_form_draw);
            } else {
                badge.setText("B");
                badge.setBackgroundResource(R.drawable.bg_form_loss);
            }
            row.addView(badge);

            TextView tvOpp = new TextView(this);
            LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tvOpp.setLayoutParams(op);
            String venuePrefix = "@".equals(fm.getAtVs()) ? "Sân khách • " : "Sân nhà • ";
            tvOpp.setText(venuePrefix + fm.getOpponentName());
            tvOpp.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvOpp.setTextSize(12f);
            tvOpp.setMaxLines(1);
            row.addView(tvOpp);

            TextView tvScore = new TextView(this);
            tvScore.setText(fm.getScore() + (!fm.getDateLabel().isEmpty() ? "  (" + fm.getDateLabel() + ")" : ""));
            tvScore.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvScore.setTextSize(11.5f);
            row.addView(tvScore);

            container.addView(row);
        }
    }

    private void bindHeaderActions(Match match, String homeName, String awayName, boolean isPostponedOrCancelled) {
        FavoritesManager favMgr = FavoritesManager.getInstance(this);
        boolean isFav = favMgr.isFavorite(homeName) || favMgr.isFavorite(awayName);
        btnDetailFavorite.setImageResource(isFav ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
        btnDetailFavorite.setOnClickListener(v -> {
            boolean curHome = favMgr.isFavorite(homeName);
            boolean curAway = favMgr.isFavorite(awayName);
            if (curHome && curAway) {
                PopupMenu popup = new PopupMenu(this, btnDetailFavorite);
                popup.getMenu().add(0, 1, 0, "✕ Bỏ yêu thích " + homeName);
                popup.getMenu().add(0, 2, 1, "✕ Bỏ yêu thích " + awayName);
                popup.getMenu().add(0, 3, 2, "✕ Bỏ yêu thích cả hai đội");
                popup.setOnMenuItemClickListener(item -> {
                    if (item.getItemId() == 1) favMgr.setFavorite(homeName, false);
                    else if (item.getItemId() == 2) favMgr.setFavorite(awayName, false);
                    else {
                        favMgr.setFavorite(homeName, false);
                        favMgr.setFavorite(awayName, false);
                    }
                    bindHeaderActions(match, homeName, awayName, isPostponedOrCancelled);
                    return true;
                });
                popup.show();
            } else if (curHome || curAway) {
                String removed = curHome ? homeName : awayName;
                favMgr.setFavorite(removed, false);
                Toast.makeText(this, "Đã bỏ " + removed + " khỏi Yêu thích", Toast.LENGTH_SHORT).show();
                bindHeaderActions(match, homeName, awayName, isPostponedOrCancelled);
            } else {
                PopupMenu popup = new PopupMenu(this, btnDetailFavorite);
                popup.getMenu().add(0, 1, 0, "⭐ Yêu thích " + homeName);
                popup.getMenu().add(0, 2, 1, "⭐ Yêu thích " + awayName);
                popup.setOnMenuItemClickListener(item -> {
                    String chosen = item.getItemId() == 1 ? homeName : awayName;
                    favMgr.setFavorite(chosen, true);
                    Toast.makeText(this, "⭐ Đã thêm " + chosen + " vào Yêu thích", Toast.LENGTH_SHORT).show();
                    bindHeaderActions(match, homeName, awayName, isPostponedOrCancelled);
                    return true;
                });
                popup.show();
            }
        });

        if (!match.isFinished() && !match.isLive() && !isPostponedOrCancelled) {
            btnDetailReminder.setVisibility(View.VISIBLE);
            boolean isRem = NotificationHelper.isReminderSet(this, match.getId());
            btnDetailReminder.setImageResource(isRem
                    ? R.drawable.ic_notifications_active : R.drawable.ic_notifications_none);
            btnDetailReminder.setOnClickListener(v -> {
                if (NotificationHelper.isReminderSet(this, match.getId())) {
                    NotificationHelper.cancelMatchReminder(this, match.getId());
                    btnDetailReminder.setImageResource(R.drawable.ic_notifications_none);
                    Toast.makeText(this, "Đã hủy nhắc nhở trận đấu.", Toast.LENGTH_SHORT).show();
                } else {
                    if (NotificationHelper.scheduleMatchReminder(this, match)) {
                        btnDetailReminder.setImageResource(R.drawable.ic_notifications_active);
                        int mins = AppSettings.getReminderLeadMinutes(this);
                        Toast.makeText(this, "🔔 Đã bật nhắc nhở " + mins + " phút trước giờ bóng lăn.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Trận đấu đã bắt đầu hoặc chưa có giờ thi đấu chính xác.", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } else {
            btnDetailReminder.setVisibility(View.GONE);
            btnDetailReminder.setOnClickListener(null);
        }
    }

    private void loadEventDetails(Match originalMatch, boolean forceRefresh) {
        String id = originalMatch.getId();
        String leagueId = originalMatch.getLeagueId();
        if (id == null || id.isEmpty() || leagueId == null || leagueId.isEmpty()) {
            swipeRefreshDetail.setRefreshing(false);
            return;
        }
        FootballApiClient.getInstance().fetchMatchSummary(leagueId, id, forceRefresh,
                new FootballApiClient.OnDataCallback<Match>() {
                    @Override
                    public void onSuccess(Match data) {
                        if (isFinishing() || isDestroyed()) return;
                        swipeRefreshDetail.setRefreshing(false);
                        if (data == null) return;

                        if (!data.getHomeTeamId().isEmpty()) originalMatch.setHomeTeamId(data.getHomeTeamId());
                        if (!data.getAwayTeamId().isEmpty()) originalMatch.setAwayTeamId(data.getAwayTeamId());
                        if (data.getHomeScore() != null && !data.getHomeScore().equals("-")) {
                            originalMatch.setHomeScore(data.getHomeScore());
                        }
                        if (data.getAwayScore() != null && !data.getAwayScore().equals("-")) {
                            originalMatch.setAwayScore(data.getAwayScore());
                        }
                        if (data.getStatusDetail() != null && !data.getStatusDetail().isEmpty()) {
                            originalMatch.setLive(data.isLive());
                            originalMatch.setFinished(data.isFinished());
                            originalMatch.setStatusDetail(data.getStatusDetail());
                        }
                        if (data.getVenue() != null && !data.getVenue().isEmpty()) {
                            originalMatch.setVenue(data.getVenue());
                        }
                        if (data.getEvents() != null && !data.getEvents().isEmpty()) {
                            originalMatch.setEvents(data.getEvents());
                        }
                        if (!data.getHomeGoalScorers().isEmpty() || !data.getAwayGoalScorers().isEmpty()) {
                            originalMatch.setHomeGoalScorers(data.getHomeGoalScorers());
                            originalMatch.setAwayGoalScorers(data.getAwayGoalScorers());
                            originalMatch.setGoalScorersSummary(data.getGoalScorersSummary());
                        }
                        if (data.getStatistics() != null && !data.getStatistics().isEmpty()) {
                            originalMatch.setStatistics(data.getStatistics());
                        }
                        if (data.getHomeLineup() != null) {
                            originalMatch.setHomeLineup(data.getHomeLineup());
                        }
                        if (data.getAwayLineup() != null) {
                            originalMatch.setAwayLineup(data.getAwayLineup());
                        }
                        if (!data.getHomeLastFive().isEmpty()) {
                            originalMatch.setHomeLastFive(data.getHomeLastFive());
                        }
                        if (!data.getAwayLastFive().isEmpty()) {
                            originalMatch.setAwayLastFive(data.getAwayLastFive());
                        }

                        bindMatchData(originalMatch);
                    }

                    @Override
                    public void onError(String message, Match fallbackData) {
                        if (isFinishing() || isDestroyed()) return;
                        swipeRefreshDetail.setRefreshing(false);
                    }
                });
    }
}

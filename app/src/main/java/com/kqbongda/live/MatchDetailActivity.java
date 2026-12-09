package com.kqbongda.live;

import android.os.Build;
import android.os.Bundle;
import android.view.View;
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
import com.kqbongda.live.adapter.MatchEventAdapter;
import com.kqbongda.live.adapter.MatchStatAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.NotificationHelper;
import com.kqbongda.live.util.TimeUtils;

import java.util.Locale;

public class MatchDetailActivity extends AppCompatActivity {

    public static final String EXTRA_MATCH = "extra_match";
    private static final String KEY_SELECTED_TAB = "selected_detail_tab";

    private ImageView btnBack, btnDetailFavorite, btnDetailReminder;
    private ImageView imgDetailHomeLogo, imgDetailAwayLogo;
    private TextView tvDetailLeague, tvDetailVnTime, tvDetailStatus, tvDetailHomeName, tvDetailAwayName;
    private TextView tvDetailScore, tvDetailTime, tvDetailVenue, tvNoEvents, tvNoStats;
    private TextView tvDetailHomeScorers, tvDetailAwayScorers;
    private TextView tvStatsHomeLabel, tvStatsAwayLabel;
    private TextView btnTabTimeline, btnTabStats;
    private LinearLayout layoutDetailScoreboard, layoutDetailGoalScorers, cardEventsContainer, cardStatsContainer;
    private SwipeRefreshLayout swipeRefreshDetail;

    private RecyclerView rvEvents, rvStats;
    private MatchEventAdapter eventAdapter;
    private MatchStatAdapter statAdapter;

    private Match currentMatch;
    private int selectedTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_match_detail);

        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, 0);
        }

        initViews();

        currentMatch = getMatchFromIntent();
        if (currentMatch != null) {
            showTab(selectedTab);
            bindMatchData(currentMatch);
            loadEventDetails(currentMatch);
        } else {
            finish();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, selectedTab);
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
        btnDetailFavorite = findViewById(R.id.btnDetailFavorite);
        btnDetailReminder = findViewById(R.id.btnDetailReminder);
        swipeRefreshDetail = findViewById(R.id.swipeRefreshDetail);

        layoutDetailScoreboard = findViewById(R.id.layoutDetailScoreboard);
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
        tvNoStats = findViewById(R.id.tvNoStats);
        tvStatsHomeLabel = findViewById(R.id.tvStatsHomeLabel);
        tvStatsAwayLabel = findViewById(R.id.tvStatsAwayLabel);

        btnTabTimeline = findViewById(R.id.btnTabTimeline);
        btnTabStats = findViewById(R.id.btnTabStats);
        cardEventsContainer = findViewById(R.id.cardEventsContainer);
        cardStatsContainer = findViewById(R.id.cardStatsContainer);

        swipeRefreshDetail.setColorSchemeColors(ContextCompat.getColor(this, R.color.accent_green));
        swipeRefreshDetail.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(this, R.color.bg_card_elevated));
        swipeRefreshDetail.setOnRefreshListener(() -> {
            if (currentMatch != null) {
                loadEventDetails(currentMatch);
            } else {
                swipeRefreshDetail.setRefreshing(false);
            }
        });

        rvEvents = findViewById(R.id.rvEvents);
        rvEvents.setLayoutManager(new LinearLayoutManager(this));
        eventAdapter = new MatchEventAdapter();
        rvEvents.setAdapter(eventAdapter);

        rvStats = findViewById(R.id.rvStats);
        rvStats.setLayoutManager(new LinearLayoutManager(this));
        statAdapter = new MatchStatAdapter();
        rvStats.setAdapter(statAdapter);

        btnBack.setOnClickListener(v -> finish());
        btnTabTimeline.setOnClickListener(v -> showTab(0));
        btnTabStats.setOnClickListener(v -> showTab(1));
    }

    private void showTab(int tab) {
        selectedTab = tab;
        if (tab == 0) {
            btnTabTimeline.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnTabTimeline.setTextColor(ContextCompat.getColor(this, R.color.text_white));

            btnTabStats.setBackground(null);
            btnTabStats.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

            cardEventsContainer.setVisibility(View.VISIBLE);
            cardStatsContainer.setVisibility(View.GONE);
        } else {
            btnTabStats.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnTabStats.setTextColor(ContextCompat.getColor(this, R.color.text_white));

            btnTabTimeline.setBackground(null);
            btnTabTimeline.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

            cardEventsContainer.setVisibility(View.GONE);
            cardStatsContainer.setVisibility(View.VISIBLE);
        }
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

        if (isHalftime) {
            tvDetailStatus.setText("⏸️ NGHỈ GIỮA HIỆP");
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_halftime);
            tvDetailTime.setText("HT");
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.accent_amber));
        } else if (match.isLive()) {
            tvDetailStatus.setText("🔴 TRỰC TIẾP");
            tvDetailStatus.setBackgroundResource(R.drawable.bg_badge_live);
            tvDetailTime.setText(!statusDetail.isEmpty() ? statusDetail : "LIVE");
            tvDetailTime.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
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

        if (match.getVenue() != null && !match.getVenue().isEmpty()) {
            tvDetailVenue.setText(match.getVenue());
        } else {
            tvDetailVenue.setText("Sân vận động chính thức");
        }

        if (match.getHomeTeamLogo() != null && !match.getHomeTeamLogo().isEmpty()) {
            Glide.with(this)
                    .load(match.getHomeTeamLogo())
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(imgDetailHomeLogo);
        } else {
            imgDetailHomeLogo.setImageResource(R.drawable.ic_soccer);
        }

        if (match.getAwayTeamLogo() != null && !match.getAwayTeamLogo().isEmpty()) {
            Glide.with(this)
                    .load(match.getAwayTeamLogo())
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(imgDetailAwayLogo);
        } else {
            imgDetailAwayLogo.setImageResource(R.drawable.ic_soccer);
        }

        // Per-Team Goal Scorers under Scoreboard
        String homeScorers = match.getHomeGoalScorers().trim();
        String awayScorers = match.getAwayGoalScorers().trim();
        if (!homeScorers.isEmpty() || !awayScorers.isEmpty()) {
            layoutDetailGoalScorers.setVisibility(View.VISIBLE);
            tvDetailHomeScorers.setText(homeScorers);
            tvDetailAwayScorers.setText(awayScorers);
        } else {
            layoutDetailGoalScorers.setVisibility(View.GONE);
        }

        // Top Bar Favorite & Reminder Actions
        bindHeaderActions(match, homeName, awayName, isPostponedOrCancelled);

        // Events (with team color tagging)
        eventAdapter.setTeamNames(homeName, match.getHomeTeamShortName(), awayName, match.getAwayTeamShortName());
        if (match.getEvents() != null && !match.getEvents().isEmpty()) {
            eventAdapter.setEvents(match.getEvents());
            tvNoEvents.setVisibility(View.GONE);
            rvEvents.setVisibility(View.VISIBLE);
        } else {
            tvNoEvents.setVisibility(View.VISIBLE);
            rvEvents.setVisibility(View.GONE);
        }

        // Stats
        if (match.getStatistics() != null && !match.getStatistics().isEmpty()) {
            statAdapter.setStats(match.getStatistics());
            tvNoStats.setVisibility(View.GONE);
            rvStats.setVisibility(View.VISIBLE);
        } else {
            tvNoStats.setVisibility(View.VISIBLE);
            rvStats.setVisibility(View.GONE);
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
                        Toast.makeText(this, "🔔 Đã bật nhắc nhở 15 phút trước giờ bóng lăn.", Toast.LENGTH_SHORT).show();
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

    private void loadEventDetails(Match originalMatch) {
        String id = originalMatch.getId();
        String leagueId = originalMatch.getLeagueId();
        if (id == null || id.isEmpty() || leagueId == null || leagueId.isEmpty()) {
            swipeRefreshDetail.setRefreshing(false);
            return;
        }
        FootballApiClient.getInstance().fetchMatchSummary(leagueId, id, new FootballApiClient.OnDataCallback<Match>() {
            @Override
            public void onSuccess(Match data) {
                if (isFinishing() || isDestroyed()) return;
                swipeRefreshDetail.setRefreshing(false);
                if (data == null) return;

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

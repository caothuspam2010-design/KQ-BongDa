package com.kqbongda.live;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.kqbongda.live.adapter.MatchAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.model.TeamScheduleBundle;
import com.kqbongda.live.util.FavoritesManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated Club Profile screen showing recent 5-match form, upcoming fixtures, and past results.
 */
public class TeamDetailActivity extends AppCompatActivity {

    public static final String EXTRA_TEAM_ID = "extra_team_id";
    public static final String EXTRA_TEAM_NAME = "extra_team_name";
    public static final String EXTRA_TEAM_LOGO = "extra_team_logo";
    public static final String EXTRA_LEAGUE_ID = "extra_league_id";
    public static final String EXTRA_LEAGUE_NAME = "extra_league_name";

    private ImageView btnTeamBack, btnTeamFavorite, imgClubLogo;
    private TextView tvTeamBarTitle, tvClubName, tvClubLeague, btnClubUpcoming, btnClubResults, tvTeamEmpty;
    private LinearLayout layoutClubForm;
    private SwipeRefreshLayout swipeRefreshTeam;
    private RecyclerView rvTeamMatches;
    private ProgressBar pbTeamLoading;

    private MatchAdapter matchAdapter;
    private final List<Match> upcomingList = new ArrayList<>();
    private final List<Match> recentList = new ArrayList<>();
    private int selectedTab = 0; // 0 = Upcoming, 1 = Recent

    private String teamId;
    private String teamName;
    private String teamLogo;
    private String leagueId;
    private String leagueName;

    public static void start(Context context, String leagueId, String leagueName,
                             String teamId, String teamName, String teamLogo) {
        if (context == null || teamId == null || teamId.trim().isEmpty()) {
            return;
        }
        Intent intent = new Intent(context, TeamDetailActivity.class);
        intent.putExtra(EXTRA_LEAGUE_ID, leagueId);
        intent.putExtra(EXTRA_LEAGUE_NAME, leagueName);
        intent.putExtra(EXTRA_TEAM_ID, teamId);
        intent.putExtra(EXTRA_TEAM_NAME, teamName);
        intent.putExtra(EXTRA_TEAM_LOGO, teamLogo);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_team_detail);

        teamId = getIntent().getStringExtra(EXTRA_TEAM_ID);
        teamName = getIntent().getStringExtra(EXTRA_TEAM_NAME);
        teamLogo = getIntent().getStringExtra(EXTRA_TEAM_LOGO);
        leagueId = getIntent().getStringExtra(EXTRA_LEAGUE_ID);
        leagueName = getIntent().getStringExtra(EXTRA_LEAGUE_NAME);

        if (teamId == null || teamId.trim().isEmpty()) {
            finish();
            return;
        }

        initViews();
        bindHeader();
        loadTeamSchedule(false);
    }

    private void initViews() {
        btnTeamBack = findViewById(R.id.btnTeamBack);
        btnTeamFavorite = findViewById(R.id.btnTeamFavorite);
        imgClubLogo = findViewById(R.id.imgClubLogo);
        tvTeamBarTitle = findViewById(R.id.tvTeamBarTitle);
        tvClubName = findViewById(R.id.tvClubName);
        tvClubLeague = findViewById(R.id.tvClubLeague);
        layoutClubForm = findViewById(R.id.layoutClubForm);
        btnClubUpcoming = findViewById(R.id.btnClubUpcoming);
        btnClubResults = findViewById(R.id.btnClubResults);
        swipeRefreshTeam = findViewById(R.id.swipeRefreshTeam);
        rvTeamMatches = findViewById(R.id.rvTeamMatches);
        tvTeamEmpty = findViewById(R.id.tvTeamEmpty);
        pbTeamLoading = findViewById(R.id.pbTeamLoading);

        int cols = getResources().getInteger(R.integer.match_grid_columns);
        rvTeamMatches.setLayoutManager(new GridLayoutManager(this, cols));
        matchAdapter = new MatchAdapter(match -> {
            Intent intent = new Intent(this, MatchDetailActivity.class);
            intent.putExtra(MatchDetailActivity.EXTRA_MATCH, match);
            startActivity(intent);
        });
        rvTeamMatches.setAdapter(matchAdapter);

        swipeRefreshTeam.setColorSchemeColors(ContextCompat.getColor(this, R.color.accent_green));
        swipeRefreshTeam.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(this, R.color.bg_card_elevated));
        swipeRefreshTeam.setOnRefreshListener(() -> loadTeamSchedule(true));

        btnTeamBack.setOnClickListener(v -> finish());
        btnClubUpcoming.setOnClickListener(v -> showTab(0));
        btnClubResults.setOnClickListener(v -> showTab(1));
    }

    private void bindHeader() {
        String display = (teamName != null && !teamName.isEmpty()) ? teamName : "Câu Lạc Bộ";
        tvTeamBarTitle.setText(display);
        tvClubName.setText(display);
        tvClubLeague.setText(leagueName != null && !leagueName.isEmpty() ? leagueName : "Bóng Đá");

        if (teamLogo != null && !teamLogo.isEmpty()) {
            Glide.with(this)
                    .load(teamLogo)
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(imgClubLogo);
        }

        updateFavoriteIcon();
        btnTeamFavorite.setOnClickListener(v -> {
            FavoritesManager favMgr = FavoritesManager.getInstance(this);
            boolean nowFav = !favMgr.isFavorite(display);
            favMgr.setFavorite(display, nowFav);
            updateFavoriteIcon();
            Toast.makeText(this,
                    nowFav ? ("⭐ Đã thêm " + display + " vào Yêu thích") : ("Đã bỏ " + display + " khỏi Yêu thích"),
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void updateFavoriteIcon() {
        String display = (teamName != null && !teamName.isEmpty()) ? teamName : "";
        boolean isFav = FavoritesManager.getInstance(this).isFavorite(display);
        btnTeamFavorite.setImageResource(isFav ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
    }

    private void showTab(int tab) {
        selectedTab = tab;
        if (tab == 0) {
            btnClubUpcoming.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnClubUpcoming.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            btnClubResults.setBackground(null);
            btnClubResults.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        } else {
            btnClubResults.setBackgroundResource(R.drawable.bg_league_chip_selected);
            btnClubResults.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            btnClubUpcoming.setBackground(null);
            btnClubUpcoming.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
        renderActiveList();
    }

    private void renderActiveList() {
        List<Match> source = (selectedTab == 0) ? upcomingList : recentList;
        matchAdapter.setMatches(source);
        if (source.isEmpty() && pbTeamLoading.getVisibility() != View.VISIBLE) {
            tvTeamEmpty.setVisibility(View.VISIBLE);
            tvTeamEmpty.setText(selectedTab == 0
                    ? "Chưa có lịch thi đấu sắp tới cho CLB này."
                    : "Chưa có kết quả thi đấu gần đây.");
        } else {
            tvTeamEmpty.setVisibility(View.GONE);
        }
    }

    private void renderRecentFormPills() {
        layoutClubForm.removeAllViews();
        int max = Math.min(5, recentList.size());
        if (max == 0) return;

        TextView label = new TextView(this);
        label.setText("Phong độ: ");
        label.setTextSize(11f);
        label.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        layoutClubForm.addView(label);

        float density = getResources().getDisplayMetrics().density;
        int pillSize = (int) (20 * density);
        int marginEnd = (int) (4 * density);

        for (int i = 0; i < max; i++) {
            Match m = recentList.get(i);
            String res = computeTeamResult(m, teamId, teamName);
            TextView pill = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(pillSize, pillSize);
            lp.setMarginEnd(marginEnd);
            pill.setLayoutParams(lp);
            pill.setGravity(Gravity.CENTER);
            pill.setTextSize(10f);
            pill.setTextColor(ContextCompat.getColor(this, R.color.text_white));
            pill.setText(res);
            if ("T".equals(res)) {
                pill.setBackgroundResource(R.drawable.bg_form_win);
            } else if ("H".equals(res)) {
                pill.setBackgroundResource(R.drawable.bg_form_draw);
            } else {
                pill.setBackgroundResource(R.drawable.bg_form_loss);
            }
            layoutClubForm.addView(pill);
        }
    }

    private static String computeTeamResult(Match m, String targetTeamId, String targetTeamName) {
        if (m == null) return "H";
        int hScore = parseScoreSafe(m.getHomeScore());
        int aScore = parseScoreSafe(m.getAwayScore());
        if (hScore == aScore) return "H";

        boolean isHome = (targetTeamId != null && !targetTeamId.isEmpty() && targetTeamId.equals(m.getHomeTeamId()))
                || (targetTeamName != null && targetTeamName.equalsIgnoreCase(m.getHomeTeamName()));
        if (isHome) {
            return hScore > aScore ? "T" : "B";
        }
        return aScore > hScore ? "T" : "B";
    }

    private static int parseScoreSafe(String s) {
        if (s == null) return 0;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void loadTeamSchedule(boolean forceRefresh) {
        pbTeamLoading.setVisibility(View.VISIBLE);
        tvTeamEmpty.setVisibility(View.GONE);

        FootballApiClient.getInstance().fetchTeamMatches(leagueId, teamId, forceRefresh,
                new FootballApiClient.OnDataCallback<TeamScheduleBundle>() {
                    @Override
                    public void onSuccess(TeamScheduleBundle data) {
                        if (isFinishing() || isDestroyed()) return;
                        pbTeamLoading.setVisibility(View.GONE);
                        swipeRefreshTeam.setRefreshing(false);
                        if (data == null) return;

                        if (!data.getTeamName().isEmpty()) {
                            teamName = data.getTeamName();
                        }
                        if (!data.getTeamLogo().isEmpty()) {
                            teamLogo = data.getTeamLogo();
                        }
                        if (!data.getLeagueName().isEmpty()) {
                            leagueName = data.getLeagueName();
                        }
                        bindHeader();

                        upcomingList.clear();
                        upcomingList.addAll(data.getUpcomingFixtures());
                        recentList.clear();
                        recentList.addAll(data.getRecentResults());

                        renderRecentFormPills();
                        if (upcomingList.isEmpty() && !recentList.isEmpty() && selectedTab == 0) {
                            showTab(1);
                        } else {
                            renderActiveList();
                        }
                    }

                    @Override
                    public void onError(String message, TeamScheduleBundle fallbackData) {
                        if (isFinishing() || isDestroyed()) return;
                        pbTeamLoading.setVisibility(View.GONE);
                        swipeRefreshTeam.setRefreshing(false);
                        tvTeamEmpty.setVisibility(View.VISIBLE);
                        tvTeamEmpty.setText("Không thể tải lịch thi đấu CLB. Kéo xuống để thử lại.");
                    }
                });
    }
}

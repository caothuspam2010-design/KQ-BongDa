package com.kqbongda.live.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.kqbongda.live.MainActivity;
import com.kqbongda.live.MatchDetailActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.adapter.DateStripAdapter;
import com.kqbongda.live.adapter.LeagueChipAdapter;
import com.kqbongda.live.adapter.MatchAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.data.MockDataRepository;
import com.kqbongda.live.model.DateItem;
import com.kqbongda.live.model.League;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.GoalAlertMonitor;
import com.kqbongda.live.util.NetworkUtils;
import com.kqbongda.live.util.TimeUtils;
import com.kqbongda.live.widget.ScoreWidgetProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MatchesFragment extends Fragment implements RefreshableTab {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_LIVE = 1;
    private static final int FILTER_UPCOMING = 2;
    private static final int FILTER_FINISHED = 3;
    private static final int FILTER_FAV = 4;

    private int currentStatusFilter = FILTER_ALL;
    private List<League> leagueList;
    private League currentLeague;
    private List<DateItem> dateStripItems;
    private String lastTodayStr = TimeUtils.getVietnamTodayYYYYMMDD();
    private String selectedDate = lastTodayStr;

    private RecyclerView rvLeagueChips, rvDateStrip, rvMatches;
    private EditText etSearchMatches;
    private ImageView btnClearSearchMatches;
    private SwipeRefreshLayout swipeRefreshMatches;
    private ProgressBar pbLoadingMatches;
    private LinearLayout layoutEmptyMatches;
    private TextView tvEmptyMatches, tvEmptySub, btnViewUpcomingRound;
    private TextView tvDateBanner, tvLiveCount, tvOfflineBanner;
    private TextView chipFilterAll, chipFilterLive, chipFilterUpcoming, chipFilterFinished, chipFilterFav;

    private MatchAdapter matchAdapter;
    private final List<Match> allLoadedMatches = new ArrayList<>();
    private String matchSearchQuery = "";
    private boolean isViewingUpcomingRound = false;
    private boolean lastMatchesLoadError = false;
    private int matchesRequestSeq = 0;

    private final Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (isAdded() && isVisible()) {
                if (isViewingUpcomingRound) {
                    loadUpcomingRound();
                } else {
                    loadMatches(currentLeague.getId(), selectedDate, true);
                }
            }
            autoRefreshHandler.postDelayed(this, 60_000L);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_matches, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupLeagues();
        setupDateStrip();
        setupSearchBar();
        setupMatchList();
        setupStatusFilterChips();
        loadMatches(currentLeague.getId(), selectedDate, false);
    }

    @Override
    public void onResume() {
        super.onResume();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        autoRefreshHandler.postDelayed(autoRefreshRunnable, 60_000L);

        String currentToday = TimeUtils.getVietnamTodayYYYYMMDD();
        if (!currentToday.equals(lastTodayStr)) {
            boolean wasOnOldToday = lastTodayStr.equals(selectedDate);
            lastTodayStr = currentToday;
            if (wasOnOldToday) {
                selectedDate = currentToday;
            }
            setupDateStrip();
            if (wasOnOldToday && !isViewingUpcomingRound) {
                loadMatches(currentLeague.getId(), selectedDate, true);
            }
        }
        applyStatusFilter();
    }

    @Override
    public void onPause() {
        super.onPause();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }

    @Override
    public void refreshData(boolean forceRefresh) {
        if (!isAdded() || currentLeague == null) return;
        if (isViewingUpcomingRound) {
            loadUpcomingRound();
        } else {
            loadMatches(currentLeague.getId(), selectedDate, forceRefresh);
        }
    }

    private void initViews(View v) {
        rvLeagueChips = v.findViewById(R.id.rvLeagueChips);
        rvDateStrip = v.findViewById(R.id.rvDateStrip);
        etSearchMatches = v.findViewById(R.id.etSearchMatches);
        btnClearSearchMatches = v.findViewById(R.id.btnClearSearchMatches);
        rvMatches = v.findViewById(R.id.rvMatches);
        swipeRefreshMatches = v.findViewById(R.id.swipeRefreshMatches);
        pbLoadingMatches = v.findViewById(R.id.pbLoadingMatches);

        layoutEmptyMatches = v.findViewById(R.id.layoutEmptyMatches);
        tvEmptyMatches = v.findViewById(R.id.tvEmptyMatches);
        tvEmptySub = v.findViewById(R.id.tvEmptySub);
        btnViewUpcomingRound = v.findViewById(R.id.btnViewUpcomingRound);
        tvDateBanner = v.findViewById(R.id.tvDateBanner);
        tvLiveCount = v.findViewById(R.id.tvLiveCount);
        tvOfflineBanner = v.findViewById(R.id.tvOfflineBanner);

        chipFilterAll = v.findViewById(R.id.chipFilterAll);
        chipFilterLive = v.findViewById(R.id.chipFilterLive);
        chipFilterUpcoming = v.findViewById(R.id.chipFilterUpcoming);
        chipFilterFinished = v.findViewById(R.id.chipFilterFinished);
        chipFilterFav = v.findViewById(R.id.chipFilterFav);

        swipeRefreshMatches.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.accent_green));
        swipeRefreshMatches.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.bg_card_elevated));
        swipeRefreshMatches.setOnRefreshListener(() -> refreshData(true));
        btnViewUpcomingRound.setOnClickListener(view -> loadUpcomingRound());
    }

    private void setupLeagues() {
        leagueList = MockDataRepository.getMatchTabLeagues();
        currentLeague = leagueList.get(0); // "Tất cả giải"

        rvLeagueChips.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        LeagueChipAdapter adapter = new LeagueChipAdapter(leagueList, (league, position) -> {
            currentLeague = league;
            isViewingUpcomingRound = false;
            updateDateBannerFromSelected();
            loadMatches(currentLeague.getId(), selectedDate, false);
        });
        rvLeagueChips.setAdapter(adapter);
    }

    private void setupDateStrip() {
        dateStripItems = TimeUtils.generateDateStripList();
        rvDateStrip.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        DateStripAdapter adapter = new DateStripAdapter(dateStripItems, (item, position) -> {
            selectedDate = item.getDateStr();
            isViewingUpcomingRound = false;
            updateDateBannerFromSelected();
            loadMatches(currentLeague.getId(), selectedDate, false);
        });
        rvDateStrip.setAdapter(adapter);
        updateDateBannerFromSelected();
        int pos = adapter.getSelectedPosition();
        if (pos >= 0) rvDateStrip.scrollToPosition(pos);
    }

    private void setupSearchBar() {
        etSearchMatches.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                matchSearchQuery = s != null ? s.toString().trim() : "";
                btnClearSearchMatches.setVisibility(matchSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyStatusFilter();
            }
        });
        btnClearSearchMatches.setOnClickListener(v -> etSearchMatches.setText(""));
    }

    private void setupMatchList() {
        int cols = getResources().getInteger(R.integer.match_grid_columns);
        GridLayoutManager glm = new GridLayoutManager(requireContext(), cols);
        matchAdapter = new MatchAdapter(this::openMatchDetail);
        matchAdapter.setFavoriteListener((match, isNowFav) -> applyStatusFilter());
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return matchAdapter.isHeaderPosition(position) ? cols : 1;
            }
        });
        rvMatches.setLayoutManager(glm);
        rvMatches.setAdapter(matchAdapter);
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
                chips[i].setTextColor(ContextCompat.getColor(requireContext(), R.color.text_white));
            } else {
                chips[i].setBackgroundResource(R.drawable.bg_league_chip_unselected);
                chips[i].setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            }
        }
        applyStatusFilter();
    }

    private void updateDateBannerFromSelected() {
        if (tvDateBanner == null || dateStripItems == null) return;
        String leagueTag = MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(currentLeague.getId())
                ? "Tất cả giải" : currentLeague.getDisplayName();
        for (DateItem item : dateStripItems) {
            if (selectedDate != null && selectedDate.equals(item.getDateStr())) {
                if ("Hôm nay".equalsIgnoreCase(item.getDayLabel())) {
                    tvDateBanner.setText("Hôm nay • " + leagueTag + " (Giờ VN GMT+7)");
                } else {
                    tvDateBanner.setText(item.getFullLabel() + " • " + leagueTag);
                }
                return;
            }
        }
        tvDateBanner.setText("Hôm nay • " + leagueTag + " (Giờ VN GMT+7)");
    }

    private boolean matchesSearch(Match m) {
        if (matchSearchQuery.isEmpty()) return true;
        String q = matchSearchQuery.toLowerCase(Locale.ROOT);
        String home = m.getHomeTeamName() != null ? m.getHomeTeamName().toLowerCase(Locale.ROOT) : "";
        String away = m.getAwayTeamName() != null ? m.getAwayTeamName().toLowerCase(Locale.ROOT) : "";
        String hShort = m.getHomeTeamShortName() != null ? m.getHomeTeamShortName().toLowerCase(Locale.ROOT) : "";
        String aShort = m.getAwayTeamShortName() != null ? m.getAwayTeamShortName().toLowerCase(Locale.ROOT) : "";
        String lg = m.getLeagueName() != null ? m.getLeagueName().toLowerCase(Locale.ROOT) : "";
        return home.contains(q) || away.contains(q) || hShort.contains(q) || aShort.contains(q) || lg.contains(q);
    }

    private void applyStatusFilter() {
        if (!isAdded()) return;
        FavoritesManager favMgr = FavoritesManager.getInstance(requireContext());

        int countAll = 0, countLive = 0, countUp = 0, countFin = 0, countFav = 0;
        List<Match> filtered = new ArrayList<>();

        for (Match m : allLoadedMatches) {
            boolean isFav = favMgr.isFavorite(m.getHomeTeamName()) || favMgr.isFavorite(m.getAwayTeamName());
            m.setFavorite(isFav);

            if (!matchesSearch(m)) continue;

            boolean isUp = !m.isLive() && !m.isFinished() && !isPostponedOrCancelled(m);
            countAll++;
            if (m.isLive()) countLive++;
            if (isUp) countUp++;
            if (m.isFinished()) countFin++;
            if (isFav) countFav++;

            if (currentStatusFilter == FILTER_ALL
                    || (currentStatusFilter == FILTER_LIVE && m.isLive())
                    || (currentStatusFilter == FILTER_UPCOMING && isUp)
                    || (currentStatusFilter == FILTER_FINISHED && m.isFinished())
                    || (currentStatusFilter == FILTER_FAV && isFav)) {
                filtered.add(m);
            }
        }

        // Update chip dynamic counts
        chipFilterAll.setText("Tất cả (" + countAll + ")");
        chipFilterLive.setText(countLive > 0 ? ("🔴 Đang đá (" + countLive + ")") : "🔴 Đang đá");
        chipFilterUpcoming.setText(countUp > 0 ? ("⏰ Sắp đá (" + countUp + ")") : "⏰ Sắp đá");
        chipFilterFinished.setText(countFin > 0 ? ("✓ Đã xong (" + countFin + ")") : "✓ Đã xong");
        chipFilterFav.setText(countFav > 0 ? ("⭐ Yêu thích (" + countFav + ")") : "⭐ Yêu thích");

        boolean isAllMode = currentLeague != null
                && MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(currentLeague.getId())
                && !isViewingUpcomingRound;

        if (isAllMode) {
            matchAdapter.setItems(buildGroupedLeagueItems(filtered));
        } else {
            Collections.sort(filtered, (m1, m2) -> {
                if (m1.isFavorite() != m2.isFavorite()) return m1.isFavorite() ? -1 : 1;
                if (m1.isLive() != m2.isLive()) return m1.isLive() ? -1 : 1;
                return 0;
            });
            matchAdapter.setMatches(filtered);
        }

        updateEmptyState(filtered.isEmpty());
    }

    /**
     * Groups matches under League Section Headers in "Tất cả giải" mode,
     * hoisting leagues with LIVE or favorited matches first while preserving curated league priority.
     */
    private List<MatchAdapter.ListItem> buildGroupedLeagueItems(List<Match> filtered) {
        Map<String, List<Match>> byLeague = new LinkedHashMap<>();
        for (League lg : MockDataRepository.getLeagues()) {
            byLeague.put(lg.getId(), new ArrayList<>());
        }
        for (Match m : filtered) {
            String key = (m.getLeagueId() != null && !m.getLeagueId().isEmpty()) ? m.getLeagueId() : "other";
            List<Match> bucket = byLeague.get(key);
            if (bucket == null) {
                bucket = new ArrayList<>();
                byLeague.put(key, bucket);
            }
            bucket.add(m);
        }

        List<Map.Entry<String, List<Match>>> nonEmpty = new ArrayList<>();
        for (Map.Entry<String, List<Match>> e : byLeague.entrySet()) {
            if (!e.getValue().isEmpty()) {
                Collections.sort(e.getValue(), (a, b) -> {
                    if (a.isFavorite() != b.isFavorite()) return a.isFavorite() ? -1 : 1;
                    if (a.isLive() != b.isLive()) return a.isLive() ? -1 : 1;
                    return 0;
                });
                nonEmpty.add(e);
            }
        }

        Collections.sort(nonEmpty, (e1, e2) -> {
            boolean fav1 = hasFavorite(e1.getValue());
            boolean fav2 = hasFavorite(e2.getValue());
            if (fav1 != fav2) return fav1 ? -1 : 1;
            boolean live1 = hasLive(e1.getValue());
            boolean live2 = hasLive(e2.getValue());
            if (live1 != live2) return live1 ? -1 : 1;
            return 0;
        });

        List<MatchAdapter.ListItem> items = new ArrayList<>();
        for (Map.Entry<String, List<Match>> e : nonEmpty) {
            League meta = MockDataRepository.findLeagueById(e.getKey());
            String lgName = meta != null ? meta.getDisplayName() : e.getValue().get(0).getLeagueName();
            String lgLogo = meta != null ? meta.getLogoUrl() : "";
            items.add(MatchAdapter.ListItem.header(e.getKey(), lgName, lgLogo, e.getValue().size()));
            for (Match m : e.getValue()) {
                items.add(MatchAdapter.ListItem.match(m));
            }
        }
        return items;
    }

    private static boolean hasLive(List<Match> list) {
        for (Match m : list) if (m.isLive()) return true;
        return false;
    }

    private static boolean hasFavorite(List<Match> list) {
        for (Match m : list) if (m.isFavorite()) return true;
        return false;
    }

    private void updateEmptyState(boolean empty) {
        if (!empty) {
            layoutEmptyMatches.setVisibility(View.GONE);
            return;
        }
        layoutEmptyMatches.setVisibility(View.VISIBLE);
        if (lastMatchesLoadError) {
            boolean hasNetwork = NetworkUtils.isNetworkAvailable(requireContext());
            tvEmptyMatches.setText(hasNetwork ? "Không thể tải dữ liệu từ máy chủ." : "Không có kết nối mạng.");
            tvEmptySub.setText(hasNetwork
                    ? "Vui lòng kéo xuống để thử lại sau ít phút."
                    : "Vui lòng bật Wi-Fi hoặc dữ liệu di động và kéo xuống để thử lại.");
            btnViewUpcomingRound.setVisibility(View.GONE);
        } else if (!matchSearchQuery.isEmpty()) {
            tvEmptyMatches.setText("Không tìm thấy \"" + matchSearchQuery + "\".");
            tvEmptySub.setText("Thử xóa từ khóa hoặc chuyển ngày thi đấu khác.");
            btnViewUpcomingRound.setVisibility(View.GONE);
        } else if (currentStatusFilter == FILTER_ALL) {
            String todayStr = TimeUtils.getVietnamTodayYYYYMMDD();
            String dateLabel = (selectedDate != null && selectedDate.equals(todayStr)) ? "Hôm nay" : "Ngày này";
            tvEmptyMatches.setText(dateLabel + " chưa có trận đấu nào diễn ra.");
            tvEmptySub.setText("Nhấn nút bên dưới để xem lịch thi đấu vòng tiếp theo.");
            btnViewUpcomingRound.setVisibility(View.VISIBLE);
        } else {
            tvEmptyMatches.setText("Không có trận đấu nào phù hợp bộ lọc.");
            tvEmptySub.setText("Thử chọn bộ lọc \"Tất cả\" để xem toàn bộ trận đấu.");
            btnViewUpcomingRound.setVisibility(View.GONE);
        }
    }

    private void updateLiveCountBadge(List<Match> matches) {
        int liveCount = 0;
        if (matches != null) {
            for (Match m : matches) if (m.isLive()) liveCount++;
        }
        if (liveCount > 0) {
            tvLiveCount.setText("🔴 " + liveCount + " Trực tiếp");
            tvLiveCount.setVisibility(View.VISIBLE);
        } else {
            tvLiveCount.setVisibility(View.GONE);
        }
    }

    private void loadMatches(String leagueId, String dateYYYYMMDD, boolean forceRefresh) {
        final int reqId = ++matchesRequestSeq;
        isViewingUpcomingRound = false;
        lastMatchesLoadError = false;
        if (!swipeRefreshMatches.isRefreshing()) {
            pbLoadingMatches.setVisibility(View.VISIBLE);
        }
        layoutEmptyMatches.setVisibility(View.GONE);

        FootballApiClient.getInstance().fetchScoreboard(leagueId, dateYYYYMMDD, forceRefresh,
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (!isAdded() || reqId != matchesRequestSeq) return;
                        lastMatchesLoadError = false;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        stopHostRefreshAnimation();

                        tvOfflineBanner.setVisibility(FootballApiClient.getInstance().wasLastResponseFromOfflineCache()
                                ? View.VISIBLE : View.GONE);

                        allLoadedMatches.clear();
                        if (data != null) allLoadedMatches.addAll(data);
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();

                        if (TimeUtils.getVietnamTodayYYYYMMDD().equals(dateYYYYMMDD) && !allLoadedMatches.isEmpty()) {
                            GoalAlertMonitor.processMatches(requireContext(), allLoadedMatches);
                            if (MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(leagueId)) {
                                ScoreWidgetProvider.updateAllWidgetsWithMatches(requireContext(), allLoadedMatches);
                            }
                        }
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (!isAdded() || reqId != matchesRequestSeq) return;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        stopHostRefreshAnimation();
                        tvOfflineBanner.setVisibility(View.GONE);

                        allLoadedMatches.clear();
                        if (fallbackData != null) allLoadedMatches.addAll(fallbackData);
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
        layoutEmptyMatches.setVisibility(View.GONE);
        tvDateBanner.setText("Đang tải lịch thi đấu vòng tiếp theo...");

        FootballApiClient.getInstance().fetchUpcomingRoundMatches(currentLeague.getId(),
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (!isAdded() || reqId != matchesRequestSeq) return;
                        lastMatchesLoadError = false;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        stopHostRefreshAnimation();

                        allLoadedMatches.clear();
                        if (data != null && !data.isEmpty()) {
                            allLoadedMatches.addAll(data);
                            String firstDate = data.get(0).getMatchDate();
                            tvDateBanner.setText("Lịch đấu vòng sắp tới"
                                    + (firstDate != null ? " (" + firstDate + ")" : "") + " (Giờ VN)");
                        } else {
                            tvDateBanner.setText("Chưa có lịch thi đấu mới cho giải này");
                        }
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (!isAdded() || reqId != matchesRequestSeq) return;
                        pbLoadingMatches.setVisibility(View.GONE);
                        swipeRefreshMatches.setRefreshing(false);
                        stopHostRefreshAnimation();
                        allLoadedMatches.clear();
                        lastMatchesLoadError = true;
                        tvDateBanner.setText("Không thể tải lịch thi đấu vòng tiếp theo");
                        updateLiveCountBadge(allLoadedMatches);
                        applyStatusFilter();
                    }
                });
    }

    private void stopHostRefreshAnimation() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).stopRefreshAnimation();
        }
    }

    private void openMatchDetail(Match match) {
        Intent intent = new Intent(requireContext(), MatchDetailActivity.class);
        intent.putExtra(MatchDetailActivity.EXTRA_MATCH, match);
        startActivity(intent);
    }

    private static boolean isPostponedOrCancelled(Match match) {
        if (match == null || match.isLive() || match.isFinished()) return false;
        String detail = match.getStatusDetail() != null ? match.getStatusDetail().trim() : "";
        return "HOÃN".equalsIgnoreCase(detail) || "HỦY".equalsIgnoreCase(detail);
    }
}

package com.kqbongda.live.ui;

import android.content.Intent;
import android.os.Bundle;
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
import com.kqbongda.live.adapter.LeagueChipAdapter;
import com.kqbongda.live.adapter.MatchAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.data.MockDataRepository;
import com.kqbongda.live.model.League;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.NetworkUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ScheduleFragment extends Fragment implements RefreshableTab {

    private List<League> leagueList;
    private League scheduleLeague;
    private int scheduleRequestSeq = 0;

    private RecyclerView rvScheduleLeagueChips, rvScheduleMatches;
    private EditText etSearchSchedule;
    private ImageView btnClearSearchSchedule;
    private SwipeRefreshLayout swipeRefreshSchedule;
    private ProgressBar pbLoadingSchedule;
    private LinearLayout layoutEmptySchedule;
    private TextView tvEmptySchedule, tvScheduleHeader, tvScheduleSub;

    private MatchAdapter scheduleMatchAdapter;
    private final List<Match> allLoadedSchedule = new ArrayList<>();
    private String searchQuery = "";
    private boolean hasLoadedOnce = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rvScheduleLeagueChips = view.findViewById(R.id.rvScheduleLeagueChips);
        etSearchSchedule = view.findViewById(R.id.etSearchSchedule);
        btnClearSearchSchedule = view.findViewById(R.id.btnClearSearchSchedule);
        rvScheduleMatches = view.findViewById(R.id.rvScheduleMatches);
        swipeRefreshSchedule = view.findViewById(R.id.swipeRefreshSchedule);
        pbLoadingSchedule = view.findViewById(R.id.pbLoadingSchedule);
        layoutEmptySchedule = view.findViewById(R.id.layoutEmptySchedule);
        tvEmptySchedule = view.findViewById(R.id.tvEmptySchedule);
        tvScheduleHeader = view.findViewById(R.id.tvScheduleHeader);
        tvScheduleSub = view.findViewById(R.id.tvScheduleSub);

        leagueList = MockDataRepository.getLeagues();
        scheduleLeague = leagueList.get(0);

        int cols = getResources().getInteger(R.integer.match_grid_columns);
        rvScheduleMatches.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        scheduleMatchAdapter = new MatchAdapter(match -> {
            Intent intent = new Intent(requireContext(), MatchDetailActivity.class);
            intent.putExtra(MatchDetailActivity.EXTRA_MATCH, match);
            startActivity(intent);
        });
        scheduleMatchAdapter.setFavoriteListener((match, isNowFav) -> scheduleMatchAdapter.refreshItemStates());
        rvScheduleMatches.setAdapter(scheduleMatchAdapter);

        rvScheduleLeagueChips.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        LeagueChipAdapter chipAdapter = new LeagueChipAdapter(leagueList, (league, pos) -> {
            scheduleLeague = league;
            loadLeagueSchedule(league.getId(), false);
        });
        rvScheduleLeagueChips.setAdapter(chipAdapter);

        etSearchSchedule.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim() : "";
                btnClearSearchSchedule.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyFilter();
            }
        });
        btnClearSearchSchedule.setOnClickListener(v -> etSearchSchedule.setText(""));

        swipeRefreshSchedule.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.accent_green));
        swipeRefreshSchedule.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.bg_card_elevated));
        swipeRefreshSchedule.setOnRefreshListener(() -> loadLeagueSchedule(scheduleLeague.getId(), true));

        loadLeagueSchedule(scheduleLeague.getId(), false);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (scheduleMatchAdapter != null) {
            scheduleMatchAdapter.refreshItemStates();
        }
    }

    @Override
    public void refreshData(boolean forceRefresh) {
        if (!isAdded() || scheduleLeague == null) return;
        loadLeagueSchedule(scheduleLeague.getId(), forceRefresh);
    }

    private void applyFilter() {
        List<Match> filtered = new ArrayList<>();
        String q = searchQuery.toLowerCase(Locale.ROOT);
        for (Match m : allLoadedSchedule) {
            if (q.isEmpty()
                    || (m.getHomeTeamName() != null && m.getHomeTeamName().toLowerCase(Locale.ROOT).contains(q))
                    || (m.getAwayTeamName() != null && m.getAwayTeamName().toLowerCase(Locale.ROOT).contains(q))
                    || (m.getHomeTeamShortName() != null && m.getHomeTeamShortName().toLowerCase(Locale.ROOT).contains(q))
                    || (m.getAwayTeamShortName() != null && m.getAwayTeamShortName().toLowerCase(Locale.ROOT).contains(q))) {
                filtered.add(m);
            }
        }
        scheduleMatchAdapter.setMatches(filtered);
        if (filtered.isEmpty() && hasLoadedOnce && pbLoadingSchedule.getVisibility() != View.VISIBLE) {
            layoutEmptySchedule.setVisibility(View.VISIBLE);
            if (!searchQuery.isEmpty()) {
                tvEmptySchedule.setText("Không tìm thấy lịch đấu cho CLB \"" + searchQuery + "\".");
            }
        } else if (!filtered.isEmpty()) {
            layoutEmptySchedule.setVisibility(View.GONE);
        }
    }

    private void loadLeagueSchedule(String leagueId, boolean forceRefresh) {
        final int reqId = ++scheduleRequestSeq;
        if (!swipeRefreshSchedule.isRefreshing()) {
            pbLoadingSchedule.setVisibility(View.VISIBLE);
        }
        layoutEmptySchedule.setVisibility(View.GONE);
        tvScheduleHeader.setText("📅 Lịch Thi Đấu " + scheduleLeague.getDisplayName() + " (Giờ VN)");

        FootballApiClient.getInstance().fetchLeagueSchedule(leagueId, forceRefresh,
                new FootballApiClient.OnDataCallback<List<Match>>() {
                    @Override
                    public void onSuccess(List<Match> data) {
                        if (!isAdded() || reqId != scheduleRequestSeq) return;
                        hasLoadedOnce = true;
                        pbLoadingSchedule.setVisibility(View.GONE);
                        swipeRefreshSchedule.setRefreshing(false);
                        stopHostRefreshAnimation();

                        allLoadedSchedule.clear();
                        if (data != null && !data.isEmpty()) {
                            allLoadedSchedule.addAll(data);
                            tvScheduleSub.setText("Đang có " + data.size()
                                    + " trận đấu sắp tới theo Giờ Việt Nam (GMT+7)");
                            applyFilter();
                        } else {
                            scheduleMatchAdapter.setMatches(new ArrayList<>());
                            layoutEmptySchedule.setVisibility(View.VISIBLE);
                            tvEmptySchedule.setText("Chưa có lịch thi đấu mới cho giải này.");
                            tvScheduleSub.setText("Chưa có lịch thi đấu mới cho giải này");
                        }
                    }

                    @Override
                    public void onError(String message, List<Match> fallbackData) {
                        if (!isAdded() || reqId != scheduleRequestSeq) return;
                        hasLoadedOnce = true;
                        pbLoadingSchedule.setVisibility(View.GONE);
                        swipeRefreshSchedule.setRefreshing(false);
                        stopHostRefreshAnimation();

                        allLoadedSchedule.clear();
                        scheduleMatchAdapter.setMatches(new ArrayList<>());
                        layoutEmptySchedule.setVisibility(View.VISIBLE);
                        boolean hasNetwork = NetworkUtils.isNetworkAvailable(requireContext());
                        tvEmptySchedule.setText(hasNetwork
                                ? "Không thể tải lịch thi đấu từ máy chủ. Kéo xuống để thử lại."
                                : "Không có kết nối mạng. Bật Wi-Fi hoặc 4G/5G và thử lại.");
                        tvScheduleSub.setText("Không thể tải lịch thi đấu cho giải này");
                    }
                });
    }

    private void stopHostRefreshAnimation() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).stopRefreshAnimation();
        }
    }
}

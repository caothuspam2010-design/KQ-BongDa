package com.kqbongda.live.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.kqbongda.live.MainActivity;
import com.kqbongda.live.R;
import com.kqbongda.live.TeamDetailActivity;
import com.kqbongda.live.adapter.LeagueChipAdapter;
import com.kqbongda.live.adapter.StandingAdapter;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.data.MockDataRepository;
import com.kqbongda.live.model.League;
import com.kqbongda.live.model.StandingItem;
import com.kqbongda.live.util.NetworkUtils;

import java.util.ArrayList;
import java.util.List;

public class StandingsFragment extends Fragment implements RefreshableTab {

    private List<League> standingsLeagues;
    private League standingsLeague;
    private int standingsRequestSeq = 0;

    private RecyclerView rvStandingsLeagueChips, rvStandings;
    private SwipeRefreshLayout swipeRefreshStandings;
    private ProgressBar pbLoadingStandings;
    private LinearLayout layoutEmptyStandings;
    private TextView tvEmptyStandings, tvStandingsHeader, tvLegendText;

    private StandingAdapter standingAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_standings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rvStandingsLeagueChips = view.findViewById(R.id.rvStandingsLeagueChips);
        rvStandings = view.findViewById(R.id.rvStandings);
        swipeRefreshStandings = view.findViewById(R.id.swipeRefreshStandings);
        pbLoadingStandings = view.findViewById(R.id.pbLoadingStandings);
        layoutEmptyStandings = view.findViewById(R.id.layoutEmptyStandings);
        tvEmptyStandings = view.findViewById(R.id.tvEmptyStandings);
        tvStandingsHeader = view.findViewById(R.id.tvStandingsHeader);
        tvLegendText = view.findViewById(R.id.tvLegendText);

        standingsLeagues = MockDataRepository.getStandingsLeagues();
        standingsLeague = standingsLeagues.get(0);

        rvStandings.setLayoutManager(new LinearLayoutManager(requireContext()));
        standingAdapter = new StandingAdapter();
        standingAdapter.setLeagueId(standingsLeague.getId());
        standingAdapter.setTeamClickListener(item -> {
            if (!item.getTeamId().isEmpty()) {
                TeamDetailActivity.start(requireContext(),
                        standingsLeague.getId(),
                        standingsLeague.getDisplayName(),
                        item.getTeamId(),
                        item.getTeamName(),
                        item.getLogoUrl());
            }
        });
        rvStandings.setAdapter(standingAdapter);

        rvStandingsLeagueChips.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        LeagueChipAdapter chipAdapter = new LeagueChipAdapter(standingsLeagues, (league, pos) -> {
            standingsLeague = league;
            updateHeader(league);
            standingAdapter.setLeagueId(league.getId());
            loadStandings(league.getId(), false);
        });
        rvStandingsLeagueChips.setAdapter(chipAdapter);
        updateHeader(standingsLeague);

        swipeRefreshStandings.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.accent_green));
        swipeRefreshStandings.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.bg_card_elevated));
        swipeRefreshStandings.setOnRefreshListener(() -> loadStandings(standingsLeague.getId(), true));

        loadStandings(standingsLeague.getId(), false);
    }

    @Override
    public void refreshData(boolean forceRefresh) {
        if (!isAdded() || standingsLeague == null) return;
        loadStandings(standingsLeague.getId(), forceRefresh);
    }

    private void updateHeader(League league) {
        tvStandingsHeader.setText("🏆 Bảng Xếp Hạng " + league.getDisplayName());
        String id = league.getId();
        if ("uefa.champions".equalsIgnoreCase(id)
                || "uefa.europa".equalsIgnoreCase(id)
                || "uefa.europa.conf".equalsIgnoreCase(id)) {
            tvLegendText.setText("🟢 1-8: Vào thẳng vòng 1/8  •  🟡 9-24: Đá Play-off  •  🔴 25+: Bị loại");
        } else if ("ger.1".equalsIgnoreCase(id) || "fra.1".equalsIgnoreCase(id)) {
            tvLegendText.setText("🟢 Top 4: Cúp C1  •  🟡 5-6: Cúp C2  •  🔴 16-18: Xuống hạng / Play-off");
        } else if ("usa.1".equalsIgnoreCase(id) || "fifa.world".equalsIgnoreCase(id)) {
            tvLegendText.setText("🟢 Top đầu bảng đi tiếp  •  Bấm vào CLB để xem lịch & phong độ");
        } else {
            tvLegendText.setText("🟢 Top 4: Cúp C1  •  🟡 5-6: Cúp C2  •  🔴 Xuống hạng");
        }
    }

    private void loadStandings(String leagueId, boolean forceRefresh) {
        final int reqId = ++standingsRequestSeq;
        if (!swipeRefreshStandings.isRefreshing()) {
            pbLoadingStandings.setVisibility(View.VISIBLE);
        }
        layoutEmptyStandings.setVisibility(View.GONE);

        FootballApiClient.getInstance().fetchStandings(leagueId, forceRefresh,
                new FootballApiClient.OnDataCallback<List<StandingItem>>() {
                    @Override
                    public void onSuccess(List<StandingItem> data) {
                        if (!isAdded() || reqId != standingsRequestSeq) return;
                        pbLoadingStandings.setVisibility(View.GONE);
                        swipeRefreshStandings.setRefreshing(false);
                        stopHostRefreshAnimation();
                        bindResult(data);
                    }

                    @Override
                    public void onError(String message, List<StandingItem> fallbackData) {
                        if (!isAdded() || reqId != standingsRequestSeq) return;
                        pbLoadingStandings.setVisibility(View.GONE);
                        swipeRefreshStandings.setRefreshing(false);
                        stopHostRefreshAnimation();
                        bindResult(fallbackData);
                    }
                });
    }

    private void bindResult(List<StandingItem> data) {
        if (data != null && !data.isEmpty()) {
            standingAdapter.setStandings(data);
            layoutEmptyStandings.setVisibility(View.GONE);
        } else {
            standingAdapter.setStandings(new ArrayList<>());
            layoutEmptyStandings.setVisibility(View.VISIBLE);
            boolean hasNetwork = NetworkUtils.isNetworkAvailable(requireContext());
            tvEmptyStandings.setText(hasNetwork
                    ? "Giải đấu này chưa mở bảng xếp hạng mùa hiện tại."
                    : "Không có kết nối mạng. Kéo xuống để thử lại.");
        }
    }

    private void stopHostRefreshAnimation() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).stopRefreshAnimation();
        }
    }
}

package com.kqbongda.live.adapter;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.kqbongda.live.R;
import com.kqbongda.live.model.StandingItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class StandingAdapter extends RecyclerView.Adapter<StandingAdapter.ViewHolder> {

    private final List<StandingItem> standings = new ArrayList<>();
    private String currentLeagueId = "eng.1";
    private OnTeamClickListener teamClickListener;

    public interface OnTeamClickListener {
        void onTeamClick(StandingItem item);
    }

    public void setTeamClickListener(OnTeamClickListener listener) {
        this.teamClickListener = listener;
    }

    public void setLeagueId(String leagueId) {
        this.currentLeagueId = leagueId != null ? leagueId : "eng.1";
        notifyItemRangeChanged(0, standings.size());
    }

    public void setStandings(List<StandingItem> newItems) {
        List<StandingItem> target = newItems != null ? new ArrayList<>(newItems) : new ArrayList<>();
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() { return standings.size(); }

            @Override
            public int getNewListSize() { return target.size(); }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                StandingItem o = standings.get(oldPos);
                StandingItem n = target.get(newPos);
                if (!o.getTeamId().isEmpty() && !n.getTeamId().isEmpty()) {
                    return o.getTeamId().equals(n.getTeamId());
                }
                return Objects.equals(o.getTeamName(), n.getTeamName());
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                StandingItem o = standings.get(oldPos);
                StandingItem n = target.get(newPos);
                return o.getRank() == n.getRank()
                        && o.getPlayed() == n.getPlayed()
                        && o.getPoints() == n.getPoints()
                        && Objects.equals(o.getGoalDifference(), n.getGoalDifference())
                        && Objects.equals(o.getForm(), n.getForm());
            }
        });

        standings.clear();
        standings.addAll(target);
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_standing_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StandingItem item = standings.get(position);
        Context context = holder.itemView.getContext();

        holder.layoutStandingRow.setBackgroundColor(position % 2 == 1
                ? ContextCompat.getColor(context, R.color.bg_row_alt)
                : Color.TRANSPARENT);
        holder.layoutStandingRow.setFocusable(true);
        holder.layoutStandingRow.setClickable(true);
        holder.layoutStandingRow.setOnClickListener(v -> {
            if (teamClickListener != null) {
                teamClickListener.onTeamClick(item);
            }
        });

        holder.tvRank.setText(String.valueOf(item.getRank()));

        int zoneColor = Color.TRANSPARENT;
        int rankTextColor = ContextCompat.getColor(context, R.color.text_secondary);

        if ("uefa.champions".equalsIgnoreCase(currentLeagueId)
                || "uefa.europa".equalsIgnoreCase(currentLeagueId)
                || "uefa.europa.conf".equalsIgnoreCase(currentLeagueId)) {
            if (item.getRank() <= 8) {
                zoneColor = ContextCompat.getColor(context, R.color.zone_ucl);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_green);
            } else if (item.getRank() <= 24) {
                zoneColor = ContextCompat.getColor(context, R.color.zone_uel);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_amber);
            } else {
                zoneColor = ContextCompat.getColor(context, R.color.zone_relegation);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_red);
            }
        } else {
            int relegationStart = standings.size() > 0 ? Math.max(standings.size() - 2, 16) : 18;
            if (item.getRank() <= 4) {
                zoneColor = ContextCompat.getColor(context, R.color.zone_ucl);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_green);
            } else if (item.getRank() <= 6) {
                zoneColor = ContextCompat.getColor(context, R.color.zone_uel);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_amber);
            } else if (item.getRank() >= relegationStart) {
                zoneColor = ContextCompat.getColor(context, R.color.zone_relegation);
                rankTextColor = ContextCompat.getColor(context, R.color.accent_red);
            }
        }

        holder.viewZoneIndicator.setBackgroundColor(zoneColor);
        holder.tvRank.setTextColor(rankTextColor);

        holder.tvTeamName.setText(item.getTeamName());
        holder.tvPlayed.setText(String.valueOf(item.getPlayed()));
        holder.tvWon.setText(String.valueOf(item.getWon()));
        holder.tvDraw.setText(String.valueOf(item.getDraw()));
        holder.tvLost.setText(String.valueOf(item.getLost()));
        holder.tvDiff.setText(item.getGoalDifference());
        holder.tvPoints.setText(String.valueOf(item.getPoints()));

        if (item.getLogoUrl() != null && !item.getLogoUrl().isEmpty()) {
            Glide.with(context)
                    .load(item.getLogoUrl())
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(holder.imgTeamLogo);
        } else {
            holder.imgTeamLogo.setImageResource(R.drawable.ic_soccer);
        }

        bindFormDots(holder, item.getForm());
    }

    private void bindFormDots(ViewHolder holder, String form) {
        if (form == null || form.trim().isEmpty()) {
            holder.layoutForm.setVisibility(View.INVISIBLE);
            return;
        }
        holder.layoutForm.setVisibility(View.VISIBLE);
        String cleaned = form.replace(" ", "").toUpperCase(Locale.ROOT);
        String[] parts = cleaned.contains("-") ? cleaned.split("-") : cleaned.split("");

        View[] dots = {holder.dotForm1, holder.dotForm2, holder.dotForm3, holder.dotForm4, holder.dotForm5};
        int dotIdx = 0;
        for (String part : parts) {
            if (part.isEmpty() || dotIdx >= dots.length) continue;
            dots[dotIdx].setVisibility(View.VISIBLE);
            if (part.contains("W")) {
                dots[dotIdx].setBackgroundResource(R.drawable.bg_form_win);
            } else if (part.contains("D")) {
                dots[dotIdx].setBackgroundResource(R.drawable.bg_form_draw);
            } else {
                dots[dotIdx].setBackgroundResource(R.drawable.bg_form_loss);
            }
            dotIdx++;
        }
        for (int i = dotIdx; i < dots.length; i++) {
            dots[i].setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return standings.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout layoutStandingRow;
        View viewZoneIndicator;
        TextView tvRank, tvTeamName, tvPlayed, tvWon, tvDraw, tvLost, tvDiff, tvPoints;
        ImageView imgTeamLogo;
        LinearLayout layoutForm;
        View dotForm1, dotForm2, dotForm3, dotForm4, dotForm5;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutStandingRow = itemView.findViewById(R.id.layoutStandingRow);
            viewZoneIndicator = itemView.findViewById(R.id.viewZoneIndicator);
            tvRank = itemView.findViewById(R.id.tvRank);
            tvTeamName = itemView.findViewById(R.id.tvTeamName);
            tvPlayed = itemView.findViewById(R.id.tvPlayed);
            tvWon = itemView.findViewById(R.id.tvWon);
            tvDraw = itemView.findViewById(R.id.tvDraw);
            tvLost = itemView.findViewById(R.id.tvLost);
            tvDiff = itemView.findViewById(R.id.tvDiff);
            tvPoints = itemView.findViewById(R.id.tvPoints);
            imgTeamLogo = itemView.findViewById(R.id.imgTeamLogo);
            layoutForm = itemView.findViewById(R.id.layoutForm);
            dotForm1 = itemView.findViewById(R.id.dotForm1);
            dotForm2 = itemView.findViewById(R.id.dotForm2);
            dotForm3 = itemView.findViewById(R.id.dotForm3);
            dotForm4 = itemView.findViewById(R.id.dotForm4);
            dotForm5 = itemView.findViewById(R.id.dotForm5);
        }
    }
}

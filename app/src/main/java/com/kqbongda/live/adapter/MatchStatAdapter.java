package com.kqbongda.live.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kqbongda.live.R;
import com.kqbongda.live.model.MatchStatItem;

import java.util.ArrayList;
import java.util.List;

public class MatchStatAdapter extends RecyclerView.Adapter<MatchStatAdapter.ViewHolder> {

    private final List<MatchStatItem> stats = new ArrayList<>();

    public void setStats(List<MatchStatItem> list) {
        this.stats.clear();
        if (list != null) {
            this.stats.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match_stat, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MatchStatItem item = stats.get(position);
        holder.tvStatName.setText(item.getStatName());
        holder.tvStatHomeValue.setText(item.getHomeDisplay());
        holder.tvStatAwayValue.setText(item.getAwayDisplay());

        // Update bar weights
        int hPct = Math.max(1, item.getHomePercent());
        int aPct = Math.max(1, item.getAwayPercent());

        LinearLayout.LayoutParams lpHome = (LinearLayout.LayoutParams) holder.barHome.getLayoutParams();
        lpHome.weight = hPct;
        holder.barHome.setLayoutParams(lpHome);

        LinearLayout.LayoutParams lpAway = (LinearLayout.LayoutParams) holder.barAway.getLayoutParams();
        lpAway.weight = aPct;
        holder.barAway.setLayoutParams(lpAway);
    }

    @Override
    public int getItemCount() {
        return stats.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvStatName, tvStatHomeValue, tvStatAwayValue;
        View barHome, barAway;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStatName = itemView.findViewById(R.id.tvStatName);
            tvStatHomeValue = itemView.findViewById(R.id.tvStatHomeValue);
            tvStatAwayValue = itemView.findViewById(R.id.tvStatAwayValue);
            barHome = itemView.findViewById(R.id.barHome);
            barAway = itemView.findViewById(R.id.barAway);
        }
    }
}

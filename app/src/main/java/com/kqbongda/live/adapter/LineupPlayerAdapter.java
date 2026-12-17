package com.kqbongda.live.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.kqbongda.live.R;
import com.kqbongda.live.model.LineupPlayer;

import java.util.ArrayList;
import java.util.List;

public class LineupPlayerAdapter extends RecyclerView.Adapter<LineupPlayerAdapter.ViewHolder> {

    private final List<LineupPlayer> players = new ArrayList<>();

    public void setPlayers(List<LineupPlayer> items) {
        players.clear();
        if (items != null) {
            players.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lineup_player, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        LineupPlayer p = players.get(position);
        holder.tvPlayerJersey.setText(!p.getJersey().isEmpty() ? p.getJersey() : "-");
        holder.tvPlayerName.setText(p.getName());
        holder.tvPlayerPosition.setText(p.isStarter()
                ? (!p.getPosition().isEmpty() ? "Đá chính • " + p.getPosition() : "Đá chính")
                : "Dự bị");

        if (p.isSubbedIn()) {
            holder.tvPlayerSubBadge.setVisibility(View.VISIBLE);
            holder.tvPlayerSubBadge.setText("▲ Vào sân");
            holder.tvPlayerSubBadge.setBackgroundResource(R.drawable.bg_badge_upcoming);
            holder.tvPlayerSubBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_white));
        } else if (p.isSubbedOut()) {
            holder.tvPlayerSubBadge.setVisibility(View.VISIBLE);
            holder.tvPlayerSubBadge.setText("▼ Rời sân");
            holder.tvPlayerSubBadge.setBackgroundResource(R.drawable.bg_badge_halftime);
            holder.tvPlayerSubBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_white));
        } else {
            holder.tvPlayerSubBadge.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return players.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvPlayerJersey, tvPlayerName, tvPlayerPosition, tvPlayerSubBadge;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPlayerJersey = itemView.findViewById(R.id.tvPlayerJersey);
            tvPlayerName = itemView.findViewById(R.id.tvPlayerName);
            tvPlayerPosition = itemView.findViewById(R.id.tvPlayerPosition);
            tvPlayerSubBadge = itemView.findViewById(R.id.tvPlayerSubBadge);
        }
    }
}

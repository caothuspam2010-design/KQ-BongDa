package com.kqbongda.live.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.kqbongda.live.R;
import com.kqbongda.live.model.League;

import java.util.List;

public class LeagueChipAdapter extends RecyclerView.Adapter<LeagueChipAdapter.ViewHolder> {

    private final List<League> leagues;
    private int selectedPosition = 0;
    private final OnLeagueSelectedListener listener;

    public interface OnLeagueSelectedListener {
        void onLeagueSelected(League league, int position);
    }

    public LeagueChipAdapter(List<League> leagues, OnLeagueSelectedListener listener) {
        this.leagues = leagues;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_league_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        League league = leagues.get(position);
        holder.tvLeagueName.setText(league.getDisplayName());

        boolean isSelected = (position == selectedPosition);
        if (isSelected) {
            holder.chipContainer.setBackgroundResource(R.drawable.bg_league_chip_selected);
            holder.tvLeagueName.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_white));
        } else {
            holder.chipContainer.setBackgroundResource(R.drawable.bg_league_chip_unselected);
            holder.tvLeagueName.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_primary));
        }

        if ("all".equalsIgnoreCase(league.getId())) {
            holder.imgLeagueLogo.setImageResource(R.drawable.ic_soccer);
        } else if (league.getLogoUrl() != null && !league.getLogoUrl().isEmpty()) {
            Glide.with(holder.itemView.getContext())
                    .load(league.getLogoUrl())
                    .placeholder(R.drawable.ic_trophy)
                    .error(R.drawable.ic_trophy)
                    .into(holder.imgLeagueLogo);
        } else {
            holder.imgLeagueLogo.setImageResource(R.drawable.ic_trophy);
        }

        holder.itemView.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || pos == selectedPosition) {
                return;
            }
            int oldPos = selectedPosition;
            selectedPosition = pos;
            notifyItemChanged(oldPos);
            notifyItemChanged(selectedPosition);
            if (listener != null) {
                listener.onLeagueSelected(leagues.get(pos), selectedPosition);
            }
        });
    }

    @Override
    public int getItemCount() {
        return leagues.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout chipContainer;
        ImageView imgLeagueLogo;
        TextView tvLeagueName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            chipContainer = itemView.findViewById(R.id.chipContainer);
            imgLeagueLogo = itemView.findViewById(R.id.imgLeagueLogo);
            tvLeagueName = itemView.findViewById(R.id.tvLeagueName);
        }
    }
}

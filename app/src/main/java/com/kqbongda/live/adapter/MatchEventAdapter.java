package com.kqbongda.live.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kqbongda.live.R;
import com.kqbongda.live.model.MatchEvent;
import com.kqbongda.live.util.MatchEventTranslator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MatchEventAdapter extends RecyclerView.Adapter<MatchEventAdapter.ViewHolder> {

    private final List<MatchEvent> events = new ArrayList<>();

    public void setEvents(List<MatchEvent> items) {
        this.events.clear();
        if (items != null) {
            this.events.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match_event, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MatchEvent event = events.get(position);
        holder.tvEventClock.setText(event.getClock() != null && !event.getClock().isEmpty() ? event.getClock() : "--'");

        String translated = MatchEventTranslator.translateToVietnamese(event.getText());
        holder.tvEventText.setText(translated);

        String type = event.getType() != null ? event.getType().toUpperCase(Locale.ROOT) : "";
        String textLower = event.getText() != null ? event.getText().toLowerCase(Locale.ROOT) : "";
        String translatedLower = translated.toLowerCase(Locale.ROOT);
        boolean isVarOrDisallowed = type.contains("VAR")
                || translated.startsWith("🖥️")
                || textLower.startsWith("var ")
                || textLower.contains("var decision")
                || textLower.contains("disallowed")
                || textLower.contains("overturned")
                || textLower.contains("no goal")
                || translatedLower.contains("tham khảo var")
                || translatedLower.contains("bị hủy")
                || translatedLower.contains("không công nhận");

        if (!isVarOrDisallowed && (type.contains("GOAL") || textLower.contains("goal") || translated.contains("Bàn thắng"))) {
            holder.imgEventIcon.setImageResource(R.drawable.ic_soccer);
        } else if (type.contains("RED") || textLower.contains("red card") || translated.contains("Thẻ đỏ")) {
            holder.imgEventIcon.setImageResource(R.drawable.ic_red_card);
        } else if (type.contains("YELLOW") || textLower.contains("yellow card") || translated.contains("Thẻ vàng")) {
            holder.imgEventIcon.setImageResource(R.drawable.ic_yellow_card);
        } else if (type.contains("SUB") || textLower.contains("substitution") || translated.contains("Thay người")) {
            holder.imgEventIcon.setImageResource(R.drawable.ic_substitution);
        } else {
            holder.imgEventIcon.setImageResource(R.drawable.ic_info);
        }
    }

    @Override
    public int getItemCount() {
        return events.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvEventClock, tvEventText;
        ImageView imgEventIcon;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvEventClock = itemView.findViewById(R.id.tvEventClock);
            tvEventText = itemView.findViewById(R.id.tvEventText);
            imgEventIcon = itemView.findViewById(R.id.imgEventIcon);
        }
    }
}

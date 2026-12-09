package com.kqbongda.live.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.kqbongda.live.R;
import com.kqbongda.live.model.DateItem;

import java.util.List;

public class DateStripAdapter extends RecyclerView.Adapter<DateStripAdapter.ViewHolder> {

    private final List<DateItem> dateItems;
    private int selectedPosition = 0;
    private final OnDateSelectedListener listener;

    public interface OnDateSelectedListener {
        void onDateSelected(DateItem item, int position);
    }

    public DateStripAdapter(List<DateItem> dateItems, OnDateSelectedListener listener) {
        this.dateItems = dateItems;
        this.listener = listener;
        for (int i = 0; i < dateItems.size(); i++) {
            if (dateItems.get(i).isSelected()) {
                selectedPosition = i;
                break;
            }
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_date_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DateItem item = dateItems.get(position);
        holder.tvDayLabel.setText(item.getDayLabel());
        holder.tvDateFormatted.setText(item.getDateFormatted());

        boolean isSelected = (position == selectedPosition);
        if (isSelected) {
            holder.dateChipContainer.setBackgroundResource(R.drawable.bg_league_chip_selected);
            holder.tvDayLabel.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_white));
            holder.tvDateFormatted.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_white));
        } else {
            holder.dateChipContainer.setBackgroundResource(R.drawable.bg_league_chip_unselected);
            holder.tvDayLabel.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_primary));
            holder.tvDateFormatted.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_secondary));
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
                listener.onDateSelected(dateItems.get(pos), selectedPosition);
            }
        });
    }

    @Override
    public int getItemCount() {
        return dateItems.size();
    }

    public int getSelectedPosition() {
        return selectedPosition;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout dateChipContainer;
        TextView tvDayLabel, tvDateFormatted;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            dateChipContainer = itemView.findViewById(R.id.dateChipContainer);
            tvDayLabel = itemView.findViewById(R.id.tvDayLabel);
            tvDateFormatted = itemView.findViewById(R.id.tvDateFormatted);
        }
    }
}

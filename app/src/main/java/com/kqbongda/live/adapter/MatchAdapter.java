package com.kqbongda.live.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.kqbongda.live.R;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.FavoritesManager;
import com.kqbongda.live.util.NotificationHelper;
import com.kqbongda.live.util.TimeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MatchAdapter extends RecyclerView.Adapter<MatchAdapter.ViewHolder> {

    private final List<Match> matches = new ArrayList<>();
    private final OnMatchClickListener listener;
    private OnFavoriteToggleListener favoriteListener;
    private OnReminderToggleListener reminderListener;

    public interface OnMatchClickListener {
        void onMatchClick(Match match);
    }

    public interface OnFavoriteToggleListener {
        void onFavoriteToggle(Match match, boolean isNowFavorite);
    }

    public interface OnReminderToggleListener {
        void onReminderToggle(Match match, boolean isNowReminder);
    }

    public MatchAdapter(OnMatchClickListener listener) {
        this.listener = listener;
    }

    public void setFavoriteListener(OnFavoriteToggleListener favoriteListener) {
        this.favoriteListener = favoriteListener;
    }

    public void setReminderListener(OnReminderToggleListener reminderListener) {
        this.reminderListener = reminderListener;
    }

    public void setMatches(List<Match> newMatches) {
        this.matches.clear();
        if (newMatches != null) {
            this.matches.addAll(newMatches);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_match_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Match match = matches.get(position);
        Context context = holder.itemView.getContext();

        holder.tvLeague.setText(match.getLeagueName() != null && !match.getLeagueName().isEmpty()
                ? match.getLeagueName() : "Bóng Đá");

        // Favorite Star State
        FavoritesManager favMgr = FavoritesManager.getInstance(context);
        boolean homeFav = favMgr.isFavorite(match.getHomeTeamName());
        boolean awayFav = favMgr.isFavorite(match.getAwayTeamName());
        boolean isFav = homeFav || awayFav;
        match.setFavorite(isFav);

        holder.btnFavorite.setImageResource(isFav ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
        holder.btnFavorite.setOnClickListener(v -> handleFavoriteClick(context, holder, match, favMgr));

        String statusDetail = match.getStatusDetail() != null ? match.getStatusDetail().trim() : "";
        boolean isHalftime = match.isLive() && "HT".equalsIgnoreCase(statusDetail);
        boolean isPostponedOrCancelled = !match.isLive() && !match.isFinished()
                && ("HOÃN".equalsIgnoreCase(statusDetail) || "HỦY".equalsIgnoreCase(statusDetail));

        // Card border & score pill styling for live matches
        holder.cardMatch.setBackgroundResource(match.isLive() ? R.drawable.bg_match_card_live : R.drawable.bg_match_card);
        holder.tvScore.setBackgroundResource(match.isLive() ? R.drawable.bg_score_pill_live : R.drawable.bg_score_pill);

        // Reminder Bell for Upcoming Matches
        if (!match.isFinished() && !match.isLive() && !isPostponedOrCancelled) {
            holder.btnReminder.setVisibility(View.VISIBLE);
            boolean isReminder = NotificationHelper.isReminderSet(context, match.getId());
            holder.btnReminder.setImageResource(isReminder
                    ? R.drawable.ic_notifications_active : R.drawable.ic_notifications_none);

            holder.btnReminder.setOnClickListener(v -> {
                boolean wasReminder = NotificationHelper.isReminderSet(context, match.getId());
                if (wasReminder) {
                    NotificationHelper.cancelMatchReminder(context, match.getId());
                    holder.btnReminder.setImageResource(R.drawable.ic_notifications_none);
                    Toast.makeText(context, "Đã hủy nhắc nhở trận đấu.", Toast.LENGTH_SHORT).show();
                    if (reminderListener != null) {
                        reminderListener.onReminderToggle(match, false);
                    }
                } else {
                    boolean scheduled = NotificationHelper.scheduleMatchReminder(context, match);
                    if (!scheduled) {
                        Toast.makeText(context,
                                "Trận đấu đã bắt đầu hoặc chưa có giờ thi đấu chính xác.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    holder.btnReminder.setImageResource(R.drawable.ic_notifications_active);
                    if (!NotificationHelper.hasNotificationPermission(context)) {
                        Toast.makeText(context,
                                "⚠️ Đã lưu nhắc nhở, vui lòng cấp quyền Thông báo để nhận cảnh báo.",
                                Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(context,
                                "🔔 Đã bật nhắc nhở 15 phút trước giờ bóng lăn.",
                                Toast.LENGTH_SHORT).show();
                    }
                    if (reminderListener != null) {
                        reminderListener.onReminderToggle(match, true);
                    }
                }
            });
        } else {
            holder.btnReminder.setVisibility(View.GONE);
            holder.btnReminder.setOnClickListener(null);
        }

        // Format Status Badge, Time & Vietnam Date
        if (isHalftime) {
            holder.tvStatusBadge.setText("⏸️ NGHỈ GIỮA HIỆP");
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_halftime);
            holder.tvMatchTime.setText("HT");
            holder.tvMatchTime.setTextColor(ContextCompat.getColor(context, R.color.accent_amber));
            holder.tvVnTimeNote.setText("Hết hiệp 1");
            holder.tvVnTimeNote.setVisibility(View.VISIBLE);
        } else if (match.isLive()) {
            holder.tvStatusBadge.setText("🔴 TRỰC TIẾP");
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_live);
            holder.tvMatchTime.setText(!statusDetail.isEmpty() ? statusDetail : "LIVE");
            holder.tvMatchTime.setTextColor(ContextCompat.getColor(context, R.color.accent_red));
            holder.tvVnTimeNote.setText("Đang đá");
            holder.tvVnTimeNote.setVisibility(View.VISIBLE);
        } else if (match.isFinished()) {
            boolean isAet = "AET".equalsIgnoreCase(statusDetail);
            boolean isPen = "PEN".equalsIgnoreCase(statusDetail);
            holder.tvStatusBadge.setText(isPen ? "LUÂN LƯU" : (isAet ? "HIỆP PHỤ" : "KẾT THÚC"));
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_ft);
            holder.tvMatchTime.setText(isPen ? "PEN" : (isAet ? "AET" : "FT"));
            holder.tvMatchTime.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            holder.tvVnTimeNote.setText(match.getMatchDate() != null && !match.getMatchDate().isEmpty()
                    ? match.getMatchDate() : "Đã xong");
            holder.tvVnTimeNote.setVisibility(View.VISIBLE);
        } else if (isPostponedOrCancelled) {
            String badgeText = statusDetail.toUpperCase(Locale.ROOT);
            holder.tvStatusBadge.setText(badgeText);
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_ft);
            holder.tvMatchTime.setText(badgeText);
            holder.tvMatchTime.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            holder.tvVnTimeNote.setText(match.getMatchDate() != null ? match.getMatchDate() : "Tạm hoãn");
            holder.tvVnTimeNote.setVisibility(View.VISIBLE);
        } else {
            // Upcoming match: clearly show BOTH date (dd/MM) and kickoff time (HH:mm) in GMT+7
            String timeStr = !statusDetail.isEmpty() ? statusDetail : "--:--";
            String shortDate = TimeUtils.formatIsoToVietnamShortDate(match.getRawDateIso());
            String todayStr = TimeUtils.getVietnamTodayYYYYMMDD();
            boolean isToday = TimeUtils.isSameVietnamDate(match.getRawDateIso(), todayStr);

            if (!shortDate.isEmpty()) {
                holder.tvStatusBadge.setText(isToday ? ("⏰ Hôm nay • " + timeStr) : ("📅 " + shortDate + " • " + timeStr));
                holder.tvVnTimeNote.setText(isToday ? "Hôm nay • Giờ VN" : (shortDate + " • Giờ VN"));
            } else if (match.getMatchDate() != null && !match.getMatchDate().isEmpty()) {
                holder.tvStatusBadge.setText("⏰ " + match.getMatchDate());
                holder.tvVnTimeNote.setText("Giờ VN");
            } else {
                holder.tvStatusBadge.setText("⏰ Sắp đá");
                holder.tvVnTimeNote.setText("Giờ VN");
            }
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_upcoming);
            holder.tvMatchTime.setText(timeStr);
            holder.tvMatchTime.setTextColor(ContextCompat.getColor(context, R.color.text_green));
            holder.tvVnTimeNote.setVisibility(View.VISIBLE);
        }

        // Home Team
        holder.tvHomeName.setText(match.getHomeTeamName());
        if (match.getHomeTeamLogo() != null && !match.getHomeTeamLogo().isEmpty()) {
            Glide.with(context)
                    .load(match.getHomeTeamLogo())
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(holder.imgHomeLogo);
        } else {
            holder.imgHomeLogo.setImageResource(R.drawable.ic_soccer);
        }

        // Away Team
        holder.tvAwayName.setText(match.getAwayTeamName());
        if (match.getAwayTeamLogo() != null && !match.getAwayTeamLogo().isEmpty()) {
            Glide.with(context)
                    .load(match.getAwayTeamLogo())
                    .placeholder(R.drawable.ic_soccer)
                    .error(R.drawable.ic_soccer)
                    .into(holder.imgAwayLogo);
        } else {
            holder.imgAwayLogo.setImageResource(R.drawable.ic_soccer);
        }

        // Score
        if (match.isLive() || match.isFinished()) {
            holder.tvScore.setText(match.getHomeScore() + " - " + match.getAwayScore());
            holder.tvScore.setTextColor(ContextCompat.getColor(context, R.color.text_white));
        } else {
            holder.tvScore.setText("VS");
            holder.tvScore.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        }

        // Per-Team Goal Scorers (Home on left, Away on right)
        String homeScorers = match.getHomeGoalScorers().trim();
        String awayScorers = match.getAwayGoalScorers().trim();
        if (!homeScorers.isEmpty() || !awayScorers.isEmpty()) {
            holder.layoutGoalScorers.setVisibility(View.VISIBLE);
            holder.tvHomeGoalScorers.setText(homeScorers);
            holder.tvAwayGoalScorers.setText(awayScorers);
        } else {
            holder.layoutGoalScorers.setVisibility(View.GONE);
        }

        // Venue
        if (match.getVenue() != null && !match.getVenue().isEmpty()) {
            holder.tvVenue.setText(match.getVenue());
        } else {
            holder.tvVenue.setText("Sân vận động chính thức");
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onMatchClick(match);
            }
        });
    }

    private void handleFavoriteClick(Context context, ViewHolder holder, Match match, FavoritesManager favMgr) {
        String homeName = match.getHomeTeamName() != null ? match.getHomeTeamName() : "Đội nhà";
        String awayName = match.getAwayTeamName() != null ? match.getAwayTeamName() : "Đội khách";
        boolean curHomeFav = favMgr.isFavorite(homeName);
        boolean curAwayFav = favMgr.isFavorite(awayName);

        if (curHomeFav && curAwayFav) {
            PopupMenu popup = new PopupMenu(context, holder.btnFavorite);
            popup.getMenu().add(0, 1, 0, "✕ Bỏ yêu thích " + homeName);
            popup.getMenu().add(0, 2, 1, "✕ Bỏ yêu thích " + awayName);
            popup.getMenu().add(0, 3, 2, "✕ Bỏ yêu thích cả hai đội");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    favMgr.setFavorite(homeName, false);
                    Toast.makeText(context, "Đã bỏ " + homeName + " khỏi Yêu thích", Toast.LENGTH_SHORT).show();
                } else if (item.getItemId() == 2) {
                    favMgr.setFavorite(awayName, false);
                    Toast.makeText(context, "Đã bỏ " + awayName + " khỏi Yêu thích", Toast.LENGTH_SHORT).show();
                } else {
                    favMgr.setFavorite(homeName, false);
                    favMgr.setFavorite(awayName, false);
                    Toast.makeText(context, "Đã bỏ cả hai đội khỏi Yêu thích", Toast.LENGTH_SHORT).show();
                }
                boolean stillFav = favMgr.isFavorite(homeName) || favMgr.isFavorite(awayName);
                match.setFavorite(stillFav);
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos);
                if (favoriteListener != null) favoriteListener.onFavoriteToggle(match, stillFav);
                return true;
            });
            popup.show();
        } else if (curHomeFav || curAwayFav) {
            String removedTeam = curHomeFav ? homeName : awayName;
            favMgr.setFavorite(removedTeam, false);
            match.setFavorite(false);
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos);
            Toast.makeText(context, "Đã bỏ " + removedTeam + " khỏi Yêu thích", Toast.LENGTH_SHORT).show();
            if (favoriteListener != null) {
                favoriteListener.onFavoriteToggle(match, false);
            }
        } else {
            PopupMenu popup = new PopupMenu(context, holder.btnFavorite);
            popup.getMenu().add(0, 1, 0, "⭐ Yêu thích " + homeName);
            popup.getMenu().add(0, 2, 1, "⭐ Yêu thích " + awayName);
            popup.setOnMenuItemClickListener(item -> {
                String chosen = (item.getItemId() == 1) ? homeName : awayName;
                favMgr.setFavorite(chosen, true);
                match.setFavorite(true);
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos);
                Toast.makeText(context, "⭐ Đã thêm " + chosen + " vào Yêu thích", Toast.LENGTH_SHORT).show();
                if (favoriteListener != null) {
                    favoriteListener.onFavoriteToggle(match, true);
                }
                return true;
            });
            popup.show();
        }
    }

    @Override
    public int getItemCount() {
        return matches.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout cardMatch, layoutGoalScorers;
        TextView tvLeague, tvStatusBadge, tvHomeName, tvAwayName, tvScore, tvMatchTime, tvVnTimeNote;
        TextView tvHomeGoalScorers, tvAwayGoalScorers, tvVenue;
        ImageView imgHomeLogo, imgAwayLogo, btnFavorite, btnReminder;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardMatch = itemView.findViewById(R.id.cardMatch);
            layoutGoalScorers = itemView.findViewById(R.id.layoutGoalScorers);
            btnFavorite = itemView.findViewById(R.id.btnFavorite);
            btnReminder = itemView.findViewById(R.id.btnReminder);
            tvLeague = itemView.findViewById(R.id.tvLeague);
            tvStatusBadge = itemView.findViewById(R.id.tvStatusBadge);
            tvHomeName = itemView.findViewById(R.id.tvHomeName);
            tvAwayName = itemView.findViewById(R.id.tvAwayName);
            tvScore = itemView.findViewById(R.id.tvScore);
            tvMatchTime = itemView.findViewById(R.id.tvMatchTime);
            tvVnTimeNote = itemView.findViewById(R.id.tvVnTimeNote);
            tvHomeGoalScorers = itemView.findViewById(R.id.tvHomeGoalScorers);
            tvAwayGoalScorers = itemView.findViewById(R.id.tvAwayGoalScorers);
            tvVenue = itemView.findViewById(R.id.tvVenue);
            imgHomeLogo = itemView.findViewById(R.id.imgHomeLogo);
            imgAwayLogo = itemView.findViewById(R.id.imgAwayLogo);
        }
    }
}

package com.kqbongda.live.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;

import com.kqbongda.live.model.LineupPlayer;
import com.kqbongda.live.model.TeamLineup;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a modern dark-emerald tactical football pitch with 11 starters arranged
 * by the team's parsed formation (e.g. 4-2-3-1, 4-3-3, 3-5-2).
 */
public class PitchLineupView extends View {

    private final Paint stripeDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stripeLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint circleFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint circleStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jerseyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nameBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nameTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tempRect = new RectF();

    private TeamLineup lineup;

    public PitchLineupView(Context context) {
        super(context);
        init();
    }

    public PitchLineupView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PitchLineupView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        stripeDarkPaint.setColor(Color.parseColor("#0D3B26"));
        stripeLightPaint.setColor(Color.parseColor("#114A30"));

        linePaint.setColor(Color.parseColor("#66FFFFFF"));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(1.4f));

        circleFillPaint.setStyle(Paint.Style.FILL);

        circleStrokePaint.setColor(Color.WHITE);
        circleStrokePaint.setStyle(Paint.Style.STROKE);
        circleStrokePaint.setStrokeWidth(dp(1.8f));

        jerseyTextPaint.setColor(Color.WHITE);
        jerseyTextPaint.setTextAlign(Paint.Align.CENTER);
        jerseyTextPaint.setFakeBoldText(true);
        jerseyTextPaint.setTextSize(sp(12.5f));

        nameBgPaint.setColor(Color.parseColor("#B8070B14"));
        nameBgPaint.setStyle(Paint.Style.FILL);

        nameTextPaint.setColor(Color.WHITE);
        nameTextPaint.setTextAlign(Paint.Align.CENTER);
        nameTextPaint.setFakeBoldText(true);
        nameTextPaint.setTextSize(sp(10.5f));

        subDotPaint.setColor(Color.parseColor("#F59E0B"));
        subDotPaint.setStyle(Paint.Style.FILL);
    }

    public void setTeamLineup(@Nullable TeamLineup lineup) {
        this.lineup = lineup;
        invalidate();
    }

    /**
     * Parses a formation string like "4-2-3-1" into row counts including GK: [1, 4, 2, 3, 1].
     */
    public static List<Integer> parseFormationRows(String formation, int totalStarters) {
        List<Integer> rows = new ArrayList<>();
        if (totalStarters <= 0) return rows;
        rows.add(1); // Goalkeeper always in row 0

        int remaining = totalStarters - 1;
        if (remaining <= 0) return rows;

        List<Integer> parsed = new ArrayList<>();
        if (formation != null && !formation.trim().isEmpty()) {
            String[] tokens = formation.trim().split("[-\\s]+");
            int sum = 0;
            for (String t : tokens) {
                try {
                    int n = Integer.parseInt(t.trim());
                    if (n > 0) {
                        parsed.add(n);
                        sum += n;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (!parsed.isEmpty() && sum == remaining) {
                rows.addAll(parsed);
                return rows;
            }
        }

        // Sensible default layout if formation string is missing or unusual
        if (remaining == 10) {
            rows.add(4);
            rows.add(4);
            rows.add(2);
        } else {
            int perRow = Math.max(1, (int) Math.ceil(remaining / 3.0));
            while (remaining > 0) {
                int take = Math.min(perRow, remaining);
                rows.add(take);
                remaining -= take;
            }
        }
        return rows;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float pad = dp(8f);
        float left = pad;
        float top = pad;
        float right = w - pad;
        float bottom = h - pad;
        float pitchW = right - left;
        float pitchH = bottom - top;

        // Draw turf stripes
        int stripeCount = 8;
        float stripeH = h / stripeCount;
        for (int i = 0; i < stripeCount; i++) {
            Paint p = (i % 2 == 0) ? stripeDarkPaint : stripeLightPaint;
            canvas.drawRect(0, i * stripeH, w, (i + 1) * stripeH, p);
        }

        // Outer boundary
        canvas.drawRect(left, top, right, bottom, linePaint);

        // Halfway line & center circle
        float midY = top + pitchH * 0.5f;
        canvas.drawLine(left, midY, right, midY, linePaint);
        canvas.drawCircle(left + pitchW * 0.5f, midY, Math.min(pitchW, pitchH) * 0.13f, linePaint);

        // Top penalty box & goal box
        float penW = pitchW * 0.56f;
        float penH = pitchH * 0.15f;
        float goalW = pitchW * 0.26f;
        float goalH = pitchH * 0.055f;
        float cx = left + pitchW * 0.5f;

        canvas.drawRect(cx - penW / 2f, top, cx + penW / 2f, top + penH, linePaint);
        canvas.drawRect(cx - goalW / 2f, top, cx + goalW / 2f, top + goalH, linePaint);

        // Bottom penalty box & goal box (GK defends bottom, attacks up)
        canvas.drawRect(cx - penW / 2f, bottom - penH, cx + penW / 2f, bottom, linePaint);
        canvas.drawRect(cx - goalW / 2f, bottom - goalH, cx + goalW / 2f, bottom, linePaint);

        if (lineup == null || !lineup.hasStarters()) return;

        List<LineupPlayer> starters = lineup.getStarters();
        List<Integer> rows = parseFormationRows(lineup.getFormation(), starters.size());
        if (rows.isEmpty()) return;

        int teamBadgeColor = lineup.isHome()
                ? Color.parseColor("#10B981")
                : Color.parseColor("#0284C7");
        int gkBadgeColor = Color.parseColor("#D97706");

        float radius = dp(16f);
        float topMargin = top + dp(26f);
        float bottomMargin = bottom - dp(36f);
        float usableH = Math.max(dp(60f), bottomMargin - topMargin);
        int numRows = rows.size();

        int playerIdx = 0;
        for (int r = 0; r < numRows && playerIdx < starters.size(); r++) {
            int countInRow = rows.get(r);
            // Row 0 (GK) near bottom, attacking rows progress upward
            float yRatio = (numRows == 1) ? 0.5f : (1.0f - (r / (float) (numRows - 1)));
            float y = topMargin + yRatio * usableH;

            for (int c = 0; c < countInRow && playerIdx < starters.size(); c++) {
                LineupPlayer player = starters.get(playerIdx++);
                float x = left + ((c + 1f) / (countInRow + 1f)) * pitchW;

                circleFillPaint.setColor(r == 0 ? gkBadgeColor : teamBadgeColor);
                canvas.drawCircle(x, y, radius, circleFillPaint);
                canvas.drawCircle(x, y, radius, circleStrokePaint);

                // Subbed-out amber dot indicator
                if (player.isSubbedOut()) {
                    canvas.drawCircle(x + radius * 0.72f, y - radius * 0.72f, dp(4.5f), subDotPaint);
                }

                // Jersey number
                String jersey = !player.getJersey().isEmpty() ? player.getJersey() : String.valueOf(playerIdx);
                Paint.FontMetrics fm = jerseyTextPaint.getFontMetrics();
                float textY = y - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(jersey, x, textY, jerseyTextPaint);

                // Short player name pill beneath badge
                String label = player.getShortLastName();
                if (label.length() > 13) {
                    label = label.substring(0, 12) + "…";
                }
                float textWidth = nameTextPaint.measureText(label);
                float pillPadX = dp(6f);
                float pillTop = y + radius + dp(3f);
                float pillBottom = pillTop + dp(16f);
                tempRect.set(x - textWidth / 2f - pillPadX, pillTop, x + textWidth / 2f + pillPadX, pillBottom);
                canvas.drawRoundRect(tempRect, dp(6f), dp(6f), nameBgPaint);

                Paint.FontMetrics nfm = nameTextPaint.getFontMetrics();
                float labelY = (pillTop + pillBottom) / 2f - (nfm.ascent + nfm.descent) / 2f;
                canvas.drawText(label, x, labelY, nameTextPaint);
            }
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}

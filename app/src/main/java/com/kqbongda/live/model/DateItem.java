package com.kqbongda.live.model;

import java.io.Serializable;

public class DateItem implements Serializable {
    private String dateStr;          // YYYYMMDD e.g. "20261103"
    private String dayLabel;         // e.g. "Hôm nay", "T.Hai", "CN"
    private String dateFormatted;    // e.g. "03/11"
    private String fullLabel;        // e.g. "Thứ Ba, 03/11/2026"
    private boolean isSelected;

    public DateItem(String dateStr, String dayLabel, String dateFormatted, String fullLabel, boolean isSelected) {
        this.dateStr = dateStr;
        this.dayLabel = dayLabel;
        this.dateFormatted = dateFormatted;
        this.fullLabel = fullLabel;
        this.isSelected = isSelected;
    }

    public String getDateStr() { return dateStr; }
    public String getDayLabel() { return dayLabel; }
    public String getDateFormatted() { return dateFormatted; }
    public String getFullLabel() { return fullLabel; }
    public boolean isSelected() { return isSelected; }
    public void setSelected(boolean selected) { isSelected = selected; }
}


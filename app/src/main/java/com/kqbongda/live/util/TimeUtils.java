package com.kqbongda.live.util;

import com.kqbongda.live.model.DateItem;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class TimeUtils {

    public static final TimeZone VN_TIMEZONE = TimeZone.getTimeZone("GMT+7");
    public static final TimeZone UTC_TIMEZONE = TimeZone.getTimeZone("UTC");

    private static final String[] ISO_PATTERNS_UTC = {
            "yyyy-MM-dd'T'HH:mm'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd"
    };

    private static final String[] ISO_PATTERNS_OFFSET = {
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mmZ"
    };

    public static Date parseIsoDate(String isoString) {
        if (isoString == null || isoString.trim().isEmpty()) return null;
        String trimmed = isoString.trim();

        for (String pattern : ISO_PATTERNS_UTC) {
            SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
            sdf.setTimeZone(UTC_TIMEZONE);
            sdf.setLenient(false);
            ParsePosition pos = new ParsePosition(0);
            Date parsed = sdf.parse(trimmed, pos);
            if (parsed != null && pos.getIndex() == trimmed.length()) {
                return parsed;
            }
        }

        for (String pattern : ISO_PATTERNS_OFFSET) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
                sdf.setLenient(false);
                ParsePosition pos = new ParsePosition(0);
                Date parsed = sdf.parse(trimmed, pos);
                if (parsed != null && pos.getIndex() == trimmed.length()) {
                    return parsed;
                }
            } catch (IllegalArgumentException ignored) {
                // Pattern token 'X' may not be supported on older Android API 21-23 runtimes
            }
        }
        return null;
    }

    public static String formatIsoToVietnamTimeOnly(String isoString) {
        if (isoString == null) return "";
        Date date = parseIsoDate(isoString);
        if (date == null) return isoString;

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.forLanguageTag("vi-VN"));
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(date);
    }

    public static String formatIsoToVietnamShortDate(String isoString) {
        if (isoString == null) return "";
        Date date = parseIsoDate(isoString);
        if (date == null) return "";

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM", Locale.forLanguageTag("vi-VN"));
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(date);
    }

    public static String formatIsoToVietnamDateTime(String isoString) {
        if (isoString == null) return "";
        Date date = parseIsoDate(isoString);
        if (date == null) return isoString;

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm - dd/MM", Locale.forLanguageTag("vi-VN"));
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(date);
    }

    public static String formatIsoToVietnamFull(String isoString) {
        if (isoString == null) return "";
        Date date = parseIsoDate(isoString);
        if (date == null) return isoString;

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm - dd/MM/yyyy '(Giờ VN)'", Locale.forLanguageTag("vi-VN"));
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(date);
    }

    public static String getVietnamTodayYYYYMMDD() {
        Calendar cal = Calendar.getInstance(VN_TIMEZONE);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd", Locale.US);
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(cal.getTime());
    }

    public static String getVietnamDateYYYYMMDD(String isoString) {
        Date date = parseIsoDate(isoString);
        if (date == null) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd", Locale.US);
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(date);
    }

    public static boolean isSameVietnamDate(String isoString, String targetVnYYYYMMDD) {
        if (targetVnYYYYMMDD == null || targetVnYYYYMMDD.trim().isEmpty()) return false;
        String vnDate = getVietnamDateYYYYMMDD(isoString);
        return targetVnYYYYMMDD.trim().equals(vnDate);
    }

    public static String addDaysToYYYYMMDD(String yyyymmdd, int daysOffset) {
        if (yyyymmdd == null || yyyymmdd.trim().length() < 8) return "";
        String trimmed = yyyymmdd.trim();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd", Locale.US);
        sdf.setTimeZone(VN_TIMEZONE);
        sdf.setLenient(false);
        ParsePosition pos = new ParsePosition(0);
        Date parsed = sdf.parse(trimmed, pos);
        if (parsed == null || pos.getIndex() != trimmed.length()) return "";

        Calendar cal = Calendar.getInstance(VN_TIMEZONE);
        cal.setTime(parsed);
        cal.add(Calendar.DAY_OF_YEAR, daysOffset);
        return sdf.format(cal.getTime());
    }

    public static String getVietnamMonthYYYYMM(int monthOffset) {
        Calendar cal = Calendar.getInstance(VN_TIMEZONE);
        return getVietnamMonthYYYYMM(cal, monthOffset);
    }

    public static String getVietnamMonthYYYYMM(Calendar baseCalendar, int monthOffset) {
        Calendar cal = (Calendar) baseCalendar.clone();
        cal.setTimeZone(VN_TIMEZONE);
        // Pin to day 1 before adding months so day-31 dates never skip shorter months
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, monthOffset);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMM", Locale.US);
        sdf.setTimeZone(VN_TIMEZONE);
        return sdf.format(cal.getTime());
    }

    public static List<DateItem> generateDateStripList() {
        List<DateItem> list = new ArrayList<>();

        SimpleDateFormat sdfApi = new SimpleDateFormat("yyyyMMdd", Locale.US);
        sdfApi.setTimeZone(VN_TIMEZONE);

        SimpleDateFormat sdfDayMonth = new SimpleDateFormat("dd/MM", Locale.forLanguageTag("vi-VN"));
        sdfDayMonth.setTimeZone(VN_TIMEZONE);

        SimpleDateFormat sdfFull = new SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));
        sdfFull.setTimeZone(VN_TIMEZONE);

        for (int offset = -3; offset <= 10; offset++) {
            Calendar cal = Calendar.getInstance(VN_TIMEZONE);
            cal.add(Calendar.DAY_OF_YEAR, offset);

            String apiStr = sdfApi.format(cal.getTime());
            String dateFormatted = sdfDayMonth.format(cal.getTime());
            String fullLabel = sdfFull.format(cal.getTime());

            String dayLabel;
            if (offset == 0) {
                dayLabel = "Hôm nay";
            } else if (offset == -1) {
                dayLabel = "Hôm qua";
            } else if (offset == 1) {
                dayLabel = "Ngày mai";
            } else {
                dayLabel = getVietnameseShortDayOfWeek(cal.get(Calendar.DAY_OF_WEEK));
            }

            boolean isSelected = (offset == 0);
            list.add(new DateItem(apiStr, dayLabel, dateFormatted, fullLabel, isSelected));
        }

        return list;
    }

    private static String getVietnameseShortDayOfWeek(int dayOfWeek) {
        switch (dayOfWeek) {
            case Calendar.MONDAY: return "T.Hai";
            case Calendar.TUESDAY: return "T.Ba";
            case Calendar.WEDNESDAY: return "T.Tư";
            case Calendar.THURSDAY: return "T.Năm";
            case Calendar.FRIDAY: return "T.Sáu";
            case Calendar.SATURDAY: return "T.Bảy";
            case Calendar.SUNDAY: return "C.Nhật";
            default: return "";
        }
    }
}

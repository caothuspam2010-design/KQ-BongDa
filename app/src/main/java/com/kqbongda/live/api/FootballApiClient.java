package com.kqbongda.live.api;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kqbongda.live.data.MockDataRepository;
import com.kqbongda.live.model.League;
import com.kqbongda.live.model.LineupPlayer;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.model.MatchEvent;
import com.kqbongda.live.model.MatchStatItem;
import com.kqbongda.live.model.StandingItem;
import com.kqbongda.live.model.TeamFormMatch;
import com.kqbongda.live.model.TeamLineup;
import com.kqbongda.live.model.TeamScheduleBundle;
import com.kqbongda.live.util.GoalScorerFormatter;
import com.kqbongda.live.util.MatchEventTranslator;
import com.kqbongda.live.util.ResponseCache;
import com.kqbongda.live.util.TimeUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class FootballApiClient {

    private static final String TAG = "FootballApiClient";
    private static final String BASE_URL = "https://site.web.api.espn.com/apis/site/v2/sports/soccer/";
    private static final String STANDINGS_BASE_URL = "https://site.web.api.espn.com/apis/v2/sports/soccer/";
    private static final String PRIMARY_HOST = "site.web.api.espn.com";
    private static final String FALLBACK_HOST = "site.api.espn.com";

    private static final long TTL_TODAY_SCOREBOARD_MS = 45_000L;
    private static final long TTL_OTHER_DATE_SCOREBOARD_MS = 10 * 60 * 1000L;
    private static final long TTL_STANDINGS_MS = 10 * 60 * 1000L;
    private static final long TTL_SCHEDULE_MS = 15 * 60 * 1000L;
    private static final long TTL_SUMMARY_MS = 25_000L;
    private static final long TTL_TEAM_SCHEDULE_MS = 10 * 60 * 1000L;

    private static FootballApiClient instance;
    // Separated executors prevent fixed-pool starvation deadlock AND head-of-line blocking:
    // - coordinatorExecutor: outer orchestration tasks (never runs blocking leaf HTTP inside same pool)
    // - priorityHttpExecutor: leaf HTTP tasks for single league, schedule, standings, detail, team
    // - bulkHttpExecutor: leaf HTTP tasks strictly for "All Leagues" multi-league fan-out
    private final ExecutorService coordinatorExecutor;
    private final ExecutorService priorityHttpExecutor;
    private final ExecutorService bulkHttpExecutor;
    private final Handler mainHandler;
    private volatile boolean lastResponseFromOfflineCache = false;

    public interface OnDataCallback<T> {
        void onSuccess(T data);

        void onError(String message, T fallbackData);
    }

    private FootballApiClient() {
        this.coordinatorExecutor = Executors.newCachedThreadPool();
        this.priorityHttpExecutor = Executors.newFixedThreadPool(8);
        this.bulkHttpExecutor = Executors.newFixedThreadPool(10);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized FootballApiClient getInstance() {
        if (instance == null) {
            instance = new FootballApiClient();
        }
        return instance;
    }

    public boolean wasLastResponseFromOfflineCache() {
        return lastResponseFromOfflineCache;
    }

    private static class HttpStatusException extends Exception {
        final int code;

        HttpStatusException(int code) {
            super("HTTP error code: " + code);
            this.code = code;
        }
    }

    private String getHttpCached(String urlString, long ttlMillis, boolean forceRefresh) throws Exception {
        ResponseCache cache = ResponseCache.getInstance();
        if (!forceRefresh && ttlMillis > 0) {
            String fresh = cache.getFresh(urlString, ttlMillis);
            if (fresh != null) {
                lastResponseFromOfflineCache = false;
                return fresh;
            }
        }
        try {
            String body = getHttp(urlString);
            cache.put(urlString, body);
            lastResponseFromOfflineCache = false;
            return body;
        } catch (HttpStatusException e) {
            if (e.code == 404) {
                throw e;
            }
            String stale = cache.getStale(urlString);
            if (stale != null) {
                lastResponseFromOfflineCache = true;
                return stale;
            }
            throw e;
        } catch (Exception e) {
            String stale = cache.getStale(urlString);
            if (stale != null) {
                lastResponseFromOfflineCache = true;
                return stale;
            }
            throw e;
        }
    }

    private String getHttp(String urlString) throws Exception {
        try {
            return executeHttpGet(urlString);
        } catch (HttpStatusException e) {
            if (e.code == 404) {
                throw e;
            }
            if (urlString.contains(PRIMARY_HOST)) {
                return executeHttpGet(urlString.replace(PRIMARY_HOST, FALLBACK_HOST));
            }
            throw e;
        } catch (Exception e) {
            if (urlString.contains(PRIMARY_HOST)) {
                return executeHttpGet(urlString.replace(PRIMARY_HOST, FALLBACK_HOST));
            }
            throw e;
        }
    }

    private String executeHttpGet(String urlString) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
        conn.setRequestProperty("Accept", "application/json");

        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            throw new HttpStatusException(code);
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    public void fetchScoreboard(String leagueId, String vnDateYYYYMMDD, OnDataCallback<List<Match>> callback) {
        fetchScoreboard(leagueId, vnDateYYYYMMDD, false, callback);
    }

    /**
     * Fetches matches on the exact Vietnam Time (GMT+7) date YYYYMMDD.
     * Supports MockDataRepository.LEAGUE_ALL ("all") to aggregate all curated leagues in parallel.
     */
    public void fetchScoreboard(String leagueId, String vnDateYYYYMMDD, boolean forceRefresh,
                                OnDataCallback<List<Match>> callback) {
        if (MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(leagueId)) {
            fetchAllLeaguesScoreboard(vnDateYYYYMMDD, forceRefresh, callback);
            return;
        }
        coordinatorExecutor.execute(() -> {
            try {
                List<Match> result = fetchSingleLeagueScoreboardBlocking(
                        leagueId, vnDateYYYYMMDD, forceRefresh, priorityHttpExecutor);
                mainHandler.post(() -> callback.onSuccess(result));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), new ArrayList<>()));
            }
        });
    }

    /**
     * Fetches matches across all major leagues in parallel for the selected Vietnam date.
     * Leaf HTTP requests run on bulkHttpExecutor so they can NEVER deadlock coordinatorExecutor
     * or stall Tab 2 (Standings) / Tab 3 (Schedule) on priorityHttpExecutor.
     */
    public void fetchAllLeaguesScoreboard(String vnDateYYYYMMDD, boolean forceRefresh,
                                          OnDataCallback<List<Match>> callback) {
        coordinatorExecutor.execute(() -> {
            try {
                String targetDate = (vnDateYYYYMMDD != null && !vnDateYYYYMMDD.trim().isEmpty())
                        ? vnDateYYYYMMDD.trim()
                        : TimeUtils.getVietnamTodayYYYYMMDD();
                String prevDate = TimeUtils.addDaysToYYYYMMDD(targetDate, -1);
                long ttl = targetDate.equals(TimeUtils.getVietnamTodayYYYYMMDD())
                        ? TTL_TODAY_SCOREBOARD_MS
                        : TTL_OTHER_DATE_SCOREBOARD_MS;

                List<League> leagues = MockDataRepository.getLeagues();
                List<Future<List<Match>>> leafFutures = new ArrayList<>();
                for (League league : leagues) {
                    final String lgId = league.getId();
                    leafFutures.add(bulkHttpExecutor.submit(() -> fetchMatchesForApiDate(lgId, targetDate, ttl, forceRefresh)));
                    if (!prevDate.isEmpty()) {
                        leafFutures.add(bulkHttpExecutor.submit(() -> fetchMatchesForApiDate(lgId, prevDate, ttl, forceRefresh)));
                    }
                }

                Map<String, Match> mergedById = new LinkedHashMap<>();
                boolean anySuccess = false;
                Exception lastError = null;

                for (Future<List<Match>> f : leafFutures) {
                    try {
                        List<Match> matches = f.get(18, TimeUnit.SECONDS);
                        anySuccess = true;
                        addFilteredVnMatches(mergedById, matches, targetDate);
                    } catch (Exception e) {
                        Throwable cause = e.getCause() != null ? e.getCause() : e;
                        if (cause instanceof HttpStatusException && ((HttpStatusException) cause).code == 404) {
                            anySuccess = true;
                        } else if (cause instanceof Exception) {
                            lastError = (Exception) cause;
                        } else {
                            lastError = e;
                        }
                    }
                }

                if (!anySuccess && lastError != null) {
                    throw lastError;
                }

                List<Match> allMatches = new ArrayList<>(mergedById.values());
                sortMatchesChronologically(allMatches);
                mainHandler.post(() -> callback.onSuccess(allMatches));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), new ArrayList<>()));
            }
        });
    }

    /**
     * Synchronous helper for background Goal Alerts and Home Screen Widget updates.
     */
    public List<Match> fetchTodayTopMatchesSync(int maxLeagues, boolean forceRefresh) {
        String today = TimeUtils.getVietnamTodayYYYYMMDD();
        String prevDate = TimeUtils.addDaysToYYYYMMDD(today, -1);
        List<League> leagues = MockDataRepository.getLeagues();
        int count = Math.min(maxLeagues, leagues.size());
        List<Future<List<Match>>> leafFutures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final String lgId = leagues.get(i).getId();
            leafFutures.add(bulkHttpExecutor.submit(() -> fetchMatchesForApiDate(lgId, today, TTL_TODAY_SCOREBOARD_MS, forceRefresh)));
            if (!prevDate.isEmpty()) {
                leafFutures.add(bulkHttpExecutor.submit(() -> fetchMatchesForApiDate(lgId, prevDate, TTL_TODAY_SCOREBOARD_MS, forceRefresh)));
            }
        }

        Map<String, Match> merged = new LinkedHashMap<>();
        for (Future<List<Match>> f : leafFutures) {
            try {
                addFilteredVnMatches(merged, f.get(15, TimeUnit.SECONDS), today);
            } catch (Exception ignored) {
            }
        }
        List<Match> result = new ArrayList<>(merged.values());
        sortMatchesChronologically(result);
        return result;
    }

    private List<Match> fetchSingleLeagueScoreboardBlocking(String leagueId, String vnDateYYYYMMDD,
                                                            boolean forceRefresh,
                                                            ExecutorService leafPool) throws Exception {
        long ttl = (vnDateYYYYMMDD != null && vnDateYYYYMMDD.trim().equals(TimeUtils.getVietnamTodayYYYYMMDD()))
                ? TTL_TODAY_SCOREBOARD_MS
                : TTL_OTHER_DATE_SCOREBOARD_MS;

        if (vnDateYYYYMMDD == null || vnDateYYYYMMDD.trim().isEmpty()) {
            String jsonStr = getHttpCached(BASE_URL + leagueId + "/scoreboard", ttl, forceRefresh);
            JsonObject root = JsonParser.parseString(jsonStr).getAsJsonObject();
            List<Match> matches = filterOutStaleSeasonMatches(parseMatchesFromRoot(root, leagueId));
            sortMatchesChronologically(matches);
            return matches;
        }

        String targetDate = vnDateYYYYMMDD.trim();
        String prevDate = TimeUtils.addDaysToYYYYMMDD(targetDate, -1);

        Map<String, Match> mergedById = new LinkedHashMap<>();
        Exception lastError = null;
        boolean anySuccess = false;

        Future<List<Match>> curFuture = leafPool.submit(() -> fetchMatchesForApiDate(leagueId, targetDate, ttl, forceRefresh));
        Future<List<Match>> prevFuture = !prevDate.isEmpty()
                ? leafPool.submit(() -> fetchMatchesForApiDate(leagueId, prevDate, ttl, forceRefresh))
                : null;

        try {
            List<Match> curMatches = curFuture.get(18, TimeUnit.SECONDS);
            anySuccess = true;
            addFilteredVnMatches(mergedById, curMatches, targetDate);
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof HttpStatusException && ((HttpStatusException) cause).code == 404) {
                anySuccess = true;
            } else if (cause instanceof Exception) {
                lastError = (Exception) cause;
            } else {
                lastError = e;
            }
        }

        if (prevFuture != null) {
            try {
                List<Match> prevMatches = prevFuture.get(18, TimeUnit.SECONDS);
                anySuccess = true;
                addFilteredVnMatches(mergedById, prevMatches, targetDate);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                if (cause instanceof HttpStatusException && ((HttpStatusException) cause).code == 404) {
                    anySuccess = true;
                } else if (cause instanceof Exception) {
                    lastError = (Exception) cause;
                } else {
                    lastError = e;
                }
            }
        }

        if (!anySuccess && lastError != null) {
            throw lastError;
        }

        List<Match> result = new ArrayList<>(mergedById.values());
        sortMatchesChronologically(result);
        return result;
    }

    private List<Match> fetchMatchesForApiDate(String leagueId, String apiDate, long ttl, boolean forceRefresh) throws Exception {
        String json = getHttpCached(BASE_URL + leagueId + "/scoreboard?dates=" + apiDate, ttl, forceRefresh);
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        return parseMatchesFromRoot(root, leagueId);
    }

    private void addFilteredVnMatches(Map<String, Match> mergedById, List<Match> candidates, String targetVnDate) {
        for (Match m : candidates) {
            if (TimeUtils.isSameVietnamDate(m.getRawDateIso(), targetVnDate)) {
                String key = (m.getId() != null && !m.getId().isEmpty())
                        ? m.getId()
                        : (m.getHomeTeamName() + "_" + m.getAwayTeamName() + "_" + m.getRawDateIso());
                mergedById.put(key, m);
            }
        }
    }

    public void fetchUpcomingRoundMatches(String leagueId, OnDataCallback<List<Match>> callback) {
        String effectiveLeague = MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(leagueId) ? "eng.1" : leagueId;
        coordinatorExecutor.execute(() -> {
            try {
                List<Match> upcoming = fetchUpcomingMatchesForMonths(effectiveLeague, false);
                if (upcoming.isEmpty()) {
                    mainHandler.post(() -> callback.onSuccess(new ArrayList<>()));
                    return;
                }

                Date earliestDate = TimeUtils.parseIsoDate(upcoming.get(0).getRawDateIso());
                long cutoffMillis = (earliestDate != null)
                        ? earliestDate.getTime() + (72L * 60 * 60 * 1000)
                        : Long.MAX_VALUE;

                List<Match> roundMatches = new ArrayList<>();
                for (Match m : upcoming) {
                    Date d = TimeUtils.parseIsoDate(m.getRawDateIso());
                    if (d == null || d.getTime() <= cutoffMillis) {
                        roundMatches.add(m);
                    }
                }
                mainHandler.post(() -> callback.onSuccess(roundMatches));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), new ArrayList<>()));
            }
        });
    }

    public void fetchLeagueSchedule(String leagueId, OnDataCallback<List<Match>> callback) {
        fetchLeagueSchedule(leagueId, false, callback);
    }

    public void fetchLeagueSchedule(String leagueId, boolean forceRefresh, OnDataCallback<List<Match>> callback) {
        coordinatorExecutor.execute(() -> {
            try {
                List<Match> resultList = fetchLeagueScheduleSync(leagueId, forceRefresh);
                mainHandler.post(() -> callback.onSuccess(resultList));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), new ArrayList<>()));
            }
        });
    }

    /**
     * Synchronous helper for fetching up to 40 upcoming fixtures for a league.
     */
    public List<Match> fetchLeagueScheduleSync(String leagueId, boolean forceRefresh) throws Exception {
        String effectiveLeague = (leagueId == null || leagueId.trim().isEmpty()
                || MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(leagueId))
                ? "eng.1"
                : leagueId.trim();
        List<Match> upcoming = fetchUpcomingMatchesForMonths(effectiveLeague, forceRefresh);
        if (upcoming.size() > 40) {
            return new ArrayList<>(upcoming.subList(0, 40));
        }
        return upcoming;
    }

    private List<Match> fetchUpcomingMatchesForMonths(String leagueId, boolean forceRefresh) throws Exception {
        Map<String, Match> mergedById = new LinkedHashMap<>();
        long cutoffMillis = System.currentTimeMillis() - (2L * 60 * 60 * 1000);
        Exception lastError = null;
        boolean anySuccess = false;

        // Query current + next 2 months concurrently on priorityHttpExecutor for fast Schedule loading
        List<Future<List<Match>>> monthFutures = new ArrayList<>();
        for (int monthOffset = 0; monthOffset <= 2; monthOffset++) {
            final String monthStr = TimeUtils.getVietnamMonthYYYYMM(monthOffset);
            monthFutures.add(priorityHttpExecutor.submit(() -> {
                String json = getHttpCached(BASE_URL + leagueId + "/scoreboard?dates=" + monthStr, TTL_SCHEDULE_MS, forceRefresh);
                JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                return parseMatchesFromRoot(root, leagueId);
            }));
        }

        for (Future<List<Match>> f : monthFutures) {
            try {
                List<Match> monthMatches = f.get(18, TimeUnit.SECONDS);
                anySuccess = true;
                collectUpcomingMatches(mergedById, monthMatches, cutoffMillis);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                if (cause instanceof HttpStatusException && ((HttpStatusException) cause).code == 404) {
                    anySuccess = true;
                } else if (cause instanceof Exception) {
                    lastError = (Exception) cause;
                } else {
                    lastError = e;
                }
                Log.w(TAG, "Schedule month fetch skipped for " + leagueId + ": " + cause.getMessage());
            }
        }

        // If still empty (e.g., winter break or international cup), check default /scoreboard endpoint as fallback
        if (mergedById.isEmpty()) {
            try {
                String json = getHttpCached(BASE_URL + leagueId + "/scoreboard", TTL_SCHEDULE_MS, forceRefresh);
                JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                anySuccess = true;
                collectUpcomingMatches(mergedById, parseMatchesFromRoot(root, leagueId), cutoffMillis);
            } catch (Exception ignored) {
            }
        }

        if (!anySuccess && lastError != null) {
            throw lastError;
        }

        List<Match> result = new ArrayList<>(mergedById.values());
        sortMatchesChronologically(result);
        return result;
    }

    private void collectUpcomingMatches(Map<String, Match> mergedById, List<Match> list, long cutoffMillis) {
        for (Match m : list) {
            if (m.isFinished()) continue;
            Date d = TimeUtils.parseIsoDate(m.getRawDateIso());
            if (m.isLive() || d == null || d.getTime() >= cutoffMillis) {
                String key = (m.getId() != null && !m.getId().isEmpty())
                        ? m.getId()
                        : (m.getHomeTeamName() + "_" + m.getAwayTeamName() + "_" + m.getRawDateIso());
                mergedById.put(key, m);
            }
        }
    }

    private void sortMatchesChronologically(List<Match> list) {
        Collections.sort(list, (m1, m2) -> {
            Date d1 = TimeUtils.parseIsoDate(m1.getRawDateIso());
            Date d2 = TimeUtils.parseIsoDate(m2.getRawDateIso());
            if (d1 != null && d2 != null) {
                return Long.compare(d1.getTime(), d2.getTime());
            }
            if (d1 != null) return -1;
            if (d2 != null) return 1;
            return 0;
        });
    }

    private String resolveVietnameseLeagueName(String leagueId, String apiLeagueName) {
        League known = MockDataRepository.findLeagueById(leagueId);
        if (known != null && known.getDisplayName() != null && !known.getDisplayName().isEmpty()) {
            return known.getDisplayName();
        }
        return apiLeagueName != null ? apiLeagueName : "";
    }

    private List<Match> parseMatchesFromRoot(JsonObject root, String leagueId) {
        List<Match> matches = new ArrayList<>();
        String apiLeagueName = "";
        if (root.has("leagues") && root.get("leagues").isJsonArray()) {
            JsonArray leagues = root.getAsJsonArray("leagues");
            if (leagues.size() > 0 && leagues.get(0).isJsonObject()) {
                JsonObject lObj = leagues.get(0).getAsJsonObject();
                apiLeagueName = safeString(lObj, "name", "");
            }
        }
        String leagueName = resolveVietnameseLeagueName(leagueId, apiLeagueName);

        if (root.has("events") && root.get("events").isJsonArray()) {
            JsonArray events = root.getAsJsonArray("events");
            for (JsonElement evElem : events) {
                if (!evElem.isJsonObject()) continue;
                Match match = parseSingleEventObject(evElem.getAsJsonObject(), leagueId, leagueName);
                if (match != null) {
                    matches.add(match);
                }
            }
        }
        return matches;
    }

    private Match parseSingleEventObject(JsonObject evObj, String leagueId, String fallbackLeagueName) {
        Match match = new Match();
        match.setId(safeString(evObj, "id", ""));
        match.setLeagueId(leagueId);

        String seasonLeague = "";
        if (evObj.has("season") && evObj.get("season").isJsonObject()) {
            seasonLeague = safeString(evObj.getAsJsonObject("season"), "displayName", "");
        }
        match.setLeagueName(!fallbackLeagueName.isEmpty() ? fallbackLeagueName : seasonLeague);

        String rawDate = safeString(evObj, "date", "");
        if (!rawDate.isEmpty()) {
            match.setRawDateIso(rawDate);
            match.setMatchDate(TimeUtils.formatIsoToVietnamDateTime(rawDate));
            match.setKickoffTimeVn(TimeUtils.formatIsoToVietnamTimeOnly(rawDate) + " (Giờ VN)");
        }

        applyMatchStatus(match, safeObject(evObj, "status"), rawDate);

        if (evObj.has("competitions") && evObj.get("competitions").isJsonArray()) {
            JsonArray comps = evObj.getAsJsonArray("competitions");
            if (comps.size() > 0 && comps.get(0).isJsonObject()) {
                JsonObject comp = comps.get(0).getAsJsonObject();
                if (comp.has("status") && comp.get("status").isJsonObject()
                        && (match.getStatusDetail() == null || match.getStatusDetail().isEmpty())) {
                    applyMatchStatus(match, comp.getAsJsonObject("status"), rawDate);
                }
                if (comp.has("venue") && comp.get("venue").isJsonObject()) {
                    match.setVenue(safeString(comp.getAsJsonObject("venue"), "fullName", ""));
                }

                Map<String, String> teamIdMap = new HashMap<>();
                String homeTeamId = "";
                String awayTeamId = "";

                if (comp.has("competitors") && comp.get("competitors").isJsonArray()) {
                    JsonArray competitors = comp.getAsJsonArray("competitors");
                    for (JsonElement cElem : competitors) {
                        if (!cElem.isJsonObject()) continue;
                        JsonObject cObj = cElem.getAsJsonObject();
                        String teamId = safeString(cObj, "id", "");
                        String homeAway = safeString(cObj, "homeAway", "");
                        String score = extractScoreString(cObj);

                        if (!cObj.has("team") || !cObj.get("team").isJsonObject()) continue;
                        JsonObject teamObj = cObj.getAsJsonObject("team");
                        if (teamId.isEmpty()) {
                            teamId = safeString(teamObj, "id", "");
                        }
                        String tName = safeString(teamObj, "displayName", "");
                        String sName = safeString(teamObj, "shortDisplayName", tName);
                        String logo = extractLogoFromTeam(teamObj);

                        if (!teamId.isEmpty()) {
                            teamIdMap.put(teamId, sName);
                        }

                        if ("home".equalsIgnoreCase(homeAway)) {
                            homeTeamId = teamId;
                            match.setHomeTeamId(teamId);
                            match.setHomeTeamName(tName);
                            match.setHomeTeamShortName(sName);
                            match.setHomeTeamLogo(logo);
                            match.setHomeScore(score);
                        } else {
                            awayTeamId = teamId;
                            match.setAwayTeamId(teamId);
                            match.setAwayTeamName(tName);
                            match.setAwayTeamShortName(sName);
                            match.setAwayTeamLogo(logo);
                            match.setAwayScore(score);
                        }
                    }
                }

                if (comp.has("details") && comp.get("details").isJsonArray()) {
                    JsonArray details = comp.getAsJsonArray("details");
                    List<MatchEvent> eventsList = new ArrayList<>();
                    GoalScorerFormatter scorerFormatter = new GoalScorerFormatter();

                    for (JsonElement dElem : details) {
                        if (!dElem.isJsonObject()) continue;
                        JsonObject dObj = dElem.getAsJsonObject();
                        boolean isScoring = safeBool(dObj, "scoringPlay");
                        boolean isShootout = safeBool(dObj, "shootout");
                        boolean isOwnGoal = safeBool(dObj, "ownGoal");
                        boolean isPenalty = safeBool(dObj, "penaltyKick");
                        boolean isYellow = safeBool(dObj, "yellowCard");
                        boolean isRed = safeBool(dObj, "redCard");

                        String clock = "";
                        if (dObj.has("clock") && dObj.get("clock").isJsonObject()) {
                            clock = safeString(dObj.getAsJsonObject("clock"), "displayValue", "");
                        }

                        String athleteName = "";
                        if (dObj.has("athletesInvolved") && dObj.get("athletesInvolved").isJsonArray()) {
                            JsonArray athletes = dObj.getAsJsonArray("athletesInvolved");
                            if (athletes.size() > 0 && athletes.get(0).isJsonObject()) {
                                athleteName = safeString(athletes.get(0).getAsJsonObject(), "displayName", "");
                            }
                        }

                        String teamId = "";
                        if (dObj.has("team") && dObj.get("team").isJsonObject()) {
                            teamId = safeString(dObj.getAsJsonObject("team"), "id", "");
                        }
                        String teamName = getOrDefaultCompat(teamIdMap, teamId, "");
                        String scorerDisplay = !athleteName.isEmpty() ? athleteName : (!teamName.isEmpty() ? teamName : "Cầu thủ");

                        if (isScoring && !isShootout) {
                            String desc = (isOwnGoal ? "🤦♂️ Phản lưới nhà! " : (isPenalty ? "⚽ Bàn thắng (Phạt đền)! " : "⚽ Bàn thắng! "))
                                    + scorerDisplay + (!teamName.isEmpty() && !scorerDisplay.equals(teamName) ? " (" + teamName + ")" : "");
                            eventsList.add(new MatchEvent(clock, "GOAL", desc, teamName));

                            boolean isHomeGoal = isHomeTeamMatch(teamId, teamName, homeTeamId, awayTeamId,
                                    match.getHomeTeamName(), match.getHomeTeamShortName());
                            scorerFormatter.addGoal(isHomeGoal, scorerDisplay, clock, isOwnGoal, isPenalty);
                        } else if (isRed) {
                            eventsList.add(new MatchEvent(clock, "RED_CARD", "🟥 Thẻ đỏ: " + scorerDisplay, teamName));
                        } else if (isYellow) {
                            eventsList.add(new MatchEvent(clock, "YELLOW_CARD", "🟨 Thẻ vàng: " + scorerDisplay, teamName));
                        }
                    }

                    if (!eventsList.isEmpty()) {
                        match.setEvents(eventsList);
                    }
                    match.setHomeGoalScorers(scorerFormatter.formatHomeScorers());
                    match.setAwayGoalScorers(scorerFormatter.formatAwayScorers());
                    match.setGoalScorersSummary(scorerFormatter.formatCombinedSummary());
                }
            }
        }
        return match;
    }

    private static String extractScoreString(JsonObject cObj) {
        if (cObj == null || !cObj.has("score")) return "-";
        JsonElement el = cObj.get("score");
        if (el == null || el.isJsonNull()) return "-";
        if (el.isJsonPrimitive()) {
            return el.getAsString();
        }
        if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            String disp = safeString(obj, "displayValue", "");
            if (!disp.isEmpty()) return disp;
            if (obj.has("value") && obj.get("value").isJsonPrimitive()) {
                try {
                    return String.valueOf((int) Math.round(obj.get("value").getAsDouble()));
                } catch (Exception ignored) {
                }
            }
        }
        return "-";
    }

    public void fetchStandings(String leagueId, OnDataCallback<List<StandingItem>> callback) {
        fetchStandings(leagueId, false, callback);
    }

    public void fetchStandings(String leagueId, boolean forceRefresh, OnDataCallback<List<StandingItem>> callback) {
        priorityHttpExecutor.execute(() -> {
            try {
                String url = STANDINGS_BASE_URL + leagueId + "/standings";
                String jsonStr = getHttpCached(url, TTL_STANDINGS_MS, forceRefresh);
                JsonObject root = JsonParser.parseString(jsonStr).getAsJsonObject();
                List<StandingItem> standings = new ArrayList<>();

                int groupCount = 0;
                if (root.has("children") && root.get("children").isJsonArray()) {
                    JsonArray children = root.getAsJsonArray("children");
                    for (JsonElement cElem : children) {
                        if (!cElem.isJsonObject()) continue;
                        JsonObject child = cElem.getAsJsonObject();
                        if (child.has("standings") && child.get("standings").isJsonObject()) {
                            JsonObject sObj = child.getAsJsonObject("standings");
                            if (sObj.has("entries") && sObj.get("entries").isJsonArray()) {
                                List<StandingItem> groupItems = new ArrayList<>();
                                parseStandingEntries(sObj.getAsJsonArray("entries"), groupItems);
                                sortStandingGroup(groupItems);
                                standings.addAll(groupItems);
                                if (!groupItems.isEmpty()) {
                                    groupCount++;
                                }
                            }
                        }
                    }
                }

                if (standings.isEmpty() && root.has("standings") && root.get("standings").isJsonObject()) {
                    JsonObject sObj = root.getAsJsonObject("standings");
                    if (sObj.has("entries") && sObj.get("entries").isJsonArray()) {
                        parseStandingEntries(sObj.getAsJsonArray("entries"), standings);
                        sortStandingGroup(standings);
                    }
                } else if (groupCount <= 1) {
                    sortStandingGroup(standings);
                }

                mainHandler.post(() -> callback.onSuccess(standings));

            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), new ArrayList<>()));
            }
        });
    }

    private static void sortStandingGroup(List<StandingItem> group) {
        Collections.sort(group, (s1, s2) -> {
            if (s1.getRank() > 0 && s2.getRank() > 0) {
                return Integer.compare(s1.getRank(), s2.getRank());
            }
            return Integer.compare(s2.getPoints(), s1.getPoints());
        });
        for (int i = 0; i < group.size(); i++) {
            if (group.get(i).getRank() <= 0) {
                group.get(i).setRank(i + 1);
            }
        }
    }

    private List<Match> filterOutStaleSeasonMatches(List<Match> matches) {
        long minAllowedMillis = System.currentTimeMillis() - (180L * 24 * 60 * 60 * 1000);
        List<Match> fresh = new ArrayList<>();
        for (Match m : matches) {
            Date d = TimeUtils.parseIsoDate(m.getRawDateIso());
            if (d == null || d.getTime() >= minAllowedMillis) {
                fresh.add(m);
            }
        }
        return fresh;
    }

    private void parseStandingEntries(JsonArray entries, List<StandingItem> standings) {
        for (JsonElement entElem : entries) {
            if (!entElem.isJsonObject()) continue;
            JsonObject ent = entElem.getAsJsonObject();
            if (!ent.has("team") || !ent.get("team").isJsonObject()) continue;
            JsonObject team = ent.getAsJsonObject("team");
            String teamId = safeString(team, "id", "");
            String name = safeString(team, "displayName", "");
            String shortName = safeString(team, "shortDisplayName", name);
            String logo = extractLogoFromTeam(team);

            int rank = 0, played = 0, won = 0, ties = 0, lost = 0, gf = 0, ga = 0, pts = 0;
            String gd = "0";
            String form = "";

            if (ent.has("stats") && ent.get("stats").isJsonArray()) {
                JsonArray stats = ent.getAsJsonArray("stats");
                for (JsonElement sElem : stats) {
                    if (!sElem.isJsonObject()) continue;
                    JsonObject s = sElem.getAsJsonObject();
                    String sName = safeString(s, "name", "");
                    int val = safeInt(s, "value", 0);
                    String disp = safeString(s, "displayValue", "");

                    switch (sName) {
                        case "rank": rank = val; break;
                        case "gamesPlayed": played = val; break;
                        case "wins": won = val; break;
                        case "ties": ties = val; break;
                        case "losses": lost = val; break;
                        case "pointsFor": gf = val; break;
                        case "pointsAgainst": ga = val; break;
                        case "pointDifferential": gd = !disp.isEmpty() ? disp : String.valueOf(val); break;
                        case "points": pts = val; break;
                        case "form": form = disp; break;
                    }
                }
            }

            standings.add(new StandingItem(rank, teamId, name, shortName, logo, played, won, ties, lost, gf, ga, gd, pts, form));
        }
    }

    public void fetchMatchSummary(String leagueId, String eventId, OnDataCallback<Match> callback) {
        fetchMatchSummary(leagueId, eventId, false, callback);
    }

    public void fetchMatchSummary(String leagueId, String eventId, boolean forceRefresh,
                                  OnDataCallback<Match> callback) {
        priorityHttpExecutor.execute(() -> {
            try {
                String url = BASE_URL + leagueId + "/summary?event=" + eventId;
                String jsonStr = getHttpCached(url, TTL_SUMMARY_MS, forceRefresh);
                JsonObject root = JsonParser.parseString(jsonStr).getAsJsonObject();
                Match match = parseMatchSummaryRoot(root, leagueId, eventId);
                mainHandler.post(() -> callback.onSuccess(match));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), null));
            }
        });
    }

    /**
     * Public & pure parser for unit-testing ESPN /summary payloads (events, scorers, stats, rosters, lastFiveGames).
     */
    public static Match parseMatchSummaryRoot(JsonObject root, String leagueId, String eventId) {
        Match match = new Match();
        match.setId(eventId);
        match.setLeagueId(leagueId);

        String summaryHomeTeamId = "";
        String summaryAwayTeamId = "";

        if (root.has("header") && root.get("header").isJsonObject()) {
            JsonObject header = root.getAsJsonObject("header");
            if (header.has("league") && header.get("league").isJsonObject()) {
                String apiName = safeString(header.getAsJsonObject("league"), "name", "");
                League known = MockDataRepository.findLeagueById(leagueId);
                match.setLeagueName(known != null ? known.getDisplayName() : apiName);
            }
            if (header.has("competitions") && header.get("competitions").isJsonArray()) {
                JsonArray comps = header.getAsJsonArray("competitions");
                if (comps.size() > 0 && comps.get(0).isJsonObject()) {
                    JsonObject comp = comps.get(0).getAsJsonObject();

                    String rawDate = safeString(comp, "date", "");
                    if (!rawDate.isEmpty()) {
                        match.setRawDateIso(rawDate);
                        match.setMatchDate(TimeUtils.formatIsoToVietnamDateTime(rawDate));
                        match.setKickoffTimeVn(TimeUtils.formatIsoToVietnamTimeOnly(rawDate) + " (Giờ VN)");
                    }

                    applyMatchStatus(match, safeObject(comp, "status"), rawDate);

                    if (comp.has("competitors") && comp.get("competitors").isJsonArray()) {
                        JsonArray competitors = comp.getAsJsonArray("competitors");
                        for (JsonElement cElem : competitors) {
                            if (!cElem.isJsonObject()) continue;
                            JsonObject cObj = cElem.getAsJsonObject();
                            String teamId = safeString(cObj, "id", "");
                            String homeAway = safeString(cObj, "homeAway", "");
                            String score = extractScoreString(cObj);
                            if (!cObj.has("team") || !cObj.get("team").isJsonObject()) continue;
                            JsonObject teamObj = cObj.getAsJsonObject("team");
                            if (teamId.isEmpty()) {
                                teamId = safeString(teamObj, "id", "");
                            }
                            String tName = safeString(teamObj, "displayName", "");
                            String sName = safeString(teamObj, "shortDisplayName", tName);
                            String logo = extractLogoFromTeam(teamObj);

                            if ("home".equalsIgnoreCase(homeAway)) {
                                summaryHomeTeamId = teamId;
                                match.setHomeTeamId(teamId);
                                match.setHomeTeamName(tName);
                                match.setHomeTeamShortName(sName);
                                match.setHomeTeamLogo(logo);
                                match.setHomeScore(score);
                            } else {
                                summaryAwayTeamId = teamId;
                                match.setAwayTeamId(teamId);
                                match.setAwayTeamName(tName);
                                match.setAwayTeamShortName(sName);
                                match.setAwayTeamLogo(logo);
                                match.setAwayScore(score);
                            }
                        }
                    }
                }
            }
        }

        if (root.has("gameInfo") && root.get("gameInfo").isJsonObject()) {
            JsonObject gameInfo = root.getAsJsonObject("gameInfo");
            if (gameInfo.has("venue") && gameInfo.get("venue").isJsonObject()) {
                match.setVenue(safeString(gameInfo.getAsJsonObject("venue"), "fullName", ""));
            }
        }

        // Parse keyEvents & build per-team Home / Away goal scorers
        List<MatchEvent> events = new ArrayList<>();
        GoalScorerFormatter summaryScorers = new GoalScorerFormatter();
        if (root.has("keyEvents") && root.get("keyEvents").isJsonArray()) {
            JsonArray kEvents = root.getAsJsonArray("keyEvents");
            for (JsonElement kElem : kEvents) {
                if (!kElem.isJsonObject()) continue;
                JsonObject k = kElem.getAsJsonObject();
                String text = safeString(k, "text", "");
                if (text.trim().isEmpty()) continue;

                String clock = "";
                if (k.has("clock") && k.get("clock").isJsonObject()) {
                    clock = safeString(k.getAsJsonObject("clock"), "displayValue", "");
                }
                String textLower = text.toLowerCase(Locale.ROOT);
                String type = "OTHER";
                if (textLower.startsWith("var decision") || textLower.contains("disallowed")) {
                    type = "OTHER";
                } else if (textLower.contains("penalty missed") || textLower.contains("penalty saved")) {
                    type = "OTHER";
                } else if (textLower.contains("goal")) {
                    type = "GOAL";
                } else if (textLower.contains("red card") || textLower.contains("second yellow")) {
                    type = "RED_CARD";
                } else if (textLower.contains("yellow card")) {
                    type = "YELLOW_CARD";
                } else if (textLower.contains("substitution")) {
                    type = "SUB";
                }

                String teamId = "";
                String teamName = "";
                if (k.has("team") && k.get("team").isJsonObject()) {
                    JsonObject kTeam = k.getAsJsonObject("team");
                    teamId = safeString(kTeam, "id", "");
                    teamName = safeString(kTeam, "displayName", "");
                }

                boolean isScoringPlay = safeBool(k, "scoringPlay");
                boolean isShootout = safeBool(k, "shootout");
                if (isScoringPlay && !isShootout) {
                    String typeText = "";
                    if (k.has("type") && k.get("type").isJsonObject()) {
                        typeText = safeString(k.getAsJsonObject("type"), "text", "").toLowerCase(Locale.ROOT);
                    }
                    boolean isOwnGoal = typeText.contains("own goal") || textLower.startsWith("own goal");
                    boolean isPenalty = typeText.contains("penalty") || textLower.contains("converts the penalty") || textLower.startsWith("penalty goal");

                    String scorerName = "";
                    if (k.has("participants") && k.get("participants").isJsonArray()) {
                        JsonArray parts = k.getAsJsonArray("participants");
                        if (parts.size() > 0 && parts.get(0).isJsonObject()) {
                            JsonObject p0 = parts.get(0).getAsJsonObject();
                            if (p0.has("athlete") && p0.get("athlete").isJsonObject()) {
                                scorerName = safeString(p0.getAsJsonObject("athlete"), "displayName", "");
                            }
                        }
                    }
                    if (scorerName.isEmpty()) {
                        scorerName = !teamName.isEmpty() ? teamName : "Cầu thủ";
                    }
                    boolean isHomeGoal = isHomeTeamMatch(teamId, teamName, summaryHomeTeamId, summaryAwayTeamId,
                            match.getHomeTeamName(), match.getHomeTeamShortName());
                    summaryScorers.addGoal(isHomeGoal, scorerName, clock, isOwnGoal, isPenalty);
                }

                String viText = MatchEventTranslator.translateToVietnamese(text);
                events.add(new MatchEvent(clock, type, viText, teamName));
            }
        }
        match.setEvents(events);
        if (summaryScorers.hasAnyGoals()) {
            match.setHomeGoalScorers(summaryScorers.formatHomeScorers());
            match.setAwayGoalScorers(summaryScorers.formatAwayScorers());
            match.setGoalScorersSummary(summaryScorers.formatCombinedSummary());
        }

        // Parse boxscore statistics
        List<MatchStatItem> statsList = new ArrayList<>();
        if (root.has("boxscore") && root.get("boxscore").isJsonObject()) {
            JsonObject boxscore = root.getAsJsonObject("boxscore");
            if (boxscore.has("teams") && boxscore.get("teams").isJsonArray()) {
                JsonArray teams = boxscore.getAsJsonArray("teams");
                if (teams.size() >= 2 && teams.get(0).isJsonObject() && teams.get(1).isJsonObject()) {
                    JsonObject t0 = teams.get(0).getAsJsonObject();
                    JsonObject t1 = teams.get(1).getAsJsonObject();
                    JsonObject homeTeamBox = t0;
                    JsonObject awayTeamBox = t1;
                    String t0HomeAway = safeString(t0, "homeAway", "");
                    if ("away".equalsIgnoreCase(t0HomeAway)) {
                        homeTeamBox = t1;
                        awayTeamBox = t0;
                    } else if (t0HomeAway.isEmpty() && match.getAwayTeamName() != null
                            && t0.has("team") && t0.get("team").isJsonObject()) {
                        String t0Name = safeString(t0.getAsJsonObject("team"), "displayName", "");
                        if (t0Name.equalsIgnoreCase(match.getAwayTeamName())) {
                            homeTeamBox = t1;
                            awayTeamBox = t0;
                        }
                    }

                    Map<String, String> homeStatsMap = extractStatsMap(homeTeamBox);
                    Map<String, String> awayStatsMap = extractStatsMap(awayTeamBox);

                    if (!homeStatsMap.isEmpty() || !awayStatsMap.isEmpty()) {
                        addStatComparison(statsList, "Kiểm soát bóng", "possessionPct", "%", homeStatsMap, awayStatsMap, true);
                        addStatComparison(statsList, "Tổng số cú sút", "totalShots", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Sút trúng đích", "shotsOnTarget", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Phạt góc", "wonCorners", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Phạm lỗi", "foulsCommitted", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Thẻ vàng", "yellowCards", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Thẻ đỏ", "redCards", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Việt vị", "offsides", "", homeStatsMap, awayStatsMap, false);
                        addStatComparison(statsList, "Cứu thua", "saves", "", homeStatsMap, awayStatsMap, false);
                    }
                }
            }
        }
        match.setStatistics(statsList);

        // Parse rosters (Starting XI + Substitutes + Tactical Formation)
        if (root.has("rosters") && root.get("rosters").isJsonArray()) {
            JsonArray rosters = root.getAsJsonArray("rosters");
            for (JsonElement rElem : rosters) {
                if (!rElem.isJsonObject()) continue;
                JsonObject rObj = rElem.getAsJsonObject();
                String homeAway = safeString(rObj, "homeAway", "");
                String formation = safeString(rObj, "formation", "");
                String rTeamId = "";
                String rTeamName = "";
                if (rObj.has("team") && rObj.get("team").isJsonObject()) {
                    JsonObject tObj = rObj.getAsJsonObject("team");
                    rTeamId = safeString(tObj, "id", "");
                    rTeamName = safeString(tObj, "displayName", "");
                }

                List<LineupPlayer> starters = new ArrayList<>();
                List<LineupPlayer> subs = new ArrayList<>();
                if (rObj.has("roster") && rObj.get("roster").isJsonArray()) {
                    JsonArray players = rObj.getAsJsonArray("roster");
                    for (JsonElement pElem : players) {
                        if (!pElem.isJsonObject()) continue;
                        JsonObject pObj = pElem.getAsJsonObject();
                        boolean starter = safeBool(pObj, "starter");
                        boolean subbedIn = safeBool(pObj, "subbedIn");
                        boolean subbedOut = safeBool(pObj, "subbedOut");
                        String jersey = safeString(pObj, "jersey", "");
                        int place = safeInt(pObj, "formationPlace", 0);
                        String pos = "";
                        if (pObj.has("position") && pObj.get("position").isJsonObject()) {
                            pos = safeString(pObj.getAsJsonObject("position"), "abbreviation", "");
                        }
                        String pName = "";
                        if (pObj.has("athlete") && pObj.get("athlete").isJsonObject()) {
                            pName = safeString(pObj.getAsJsonObject("athlete"), "displayName", "");
                        }
                        if (pName.isEmpty()) continue;
                        LineupPlayer lp = new LineupPlayer(pName, jersey, pos, place, starter, subbedIn, subbedOut);
                        if (starter) {
                            starters.add(lp);
                        } else {
                            subs.add(lp);
                        }
                    }
                }

                Collections.sort(starters, (a, b) -> Integer.compare(a.getFormationPlace(), b.getFormationPlace()));

                boolean isHome = "home".equalsIgnoreCase(homeAway)
                        || (homeAway.isEmpty() && isHomeTeamMatch(rTeamId, rTeamName, summaryHomeTeamId, summaryAwayTeamId,
                                match.getHomeTeamName(), match.getHomeTeamShortName()));
                TeamLineup lineup = new TeamLineup(rTeamId, rTeamName, formation, isHome, starters, subs);
                if (isHome) {
                    match.setHomeLineup(lineup);
                } else {
                    match.setAwayLineup(lineup);
                }
            }
        }

        // Parse lastFiveGames (Recent 5-match Form for both teams)
        if (root.has("lastFiveGames") && root.get("lastFiveGames").isJsonArray()) {
            JsonArray formGroups = root.getAsJsonArray("lastFiveGames");
            for (int i = 0; i < formGroups.size(); i++) {
                JsonElement fgElem = formGroups.get(i);
                if (!fgElem.isJsonObject()) continue;
                JsonObject fg = fgElem.getAsJsonObject();
                String fTeamId = "";
                String fTeamName = "";
                if (fg.has("team") && fg.get("team").isJsonObject()) {
                    JsonObject tObj = fg.getAsJsonObject("team");
                    fTeamId = safeString(tObj, "id", "");
                    fTeamName = safeString(tObj, "displayName", "");
                }

                List<TeamFormMatch> formList = new ArrayList<>();
                if (fg.has("events") && fg.get("events").isJsonArray()) {
                    JsonArray fEvents = fg.getAsJsonArray("events");
                    for (JsonElement feElem : fEvents) {
                        if (!feElem.isJsonObject()) continue;
                        JsonObject fe = feElem.getAsJsonObject();
                        String mId = safeString(fe, "id", "");
                        String score = safeString(fe, "score", "");
                        String result = safeString(fe, "gameResult", "").toUpperCase(Locale.ROOT);
                        String atVs = safeString(fe, "atVs", "");
                        String gDate = safeString(fe, "gameDate", "");
                        String dateLabel = TimeUtils.formatIsoToVietnamShortDate(gDate);
                        String lgName = safeString(fe, "leagueAbbreviation", safeString(fe, "leagueName", ""));
                        String oppName = "";
                        String oppLogo = safeString(fe, "opponentLogo", "");
                        if (fe.has("opponent") && fe.get("opponent").isJsonObject()) {
                            JsonObject opp = fe.getAsJsonObject("opponent");
                            oppName = safeString(opp, "displayName", safeString(opp, "abbreviation", ""));
                            if (oppLogo.isEmpty()) {
                                oppLogo = extractLogoFromTeam(opp);
                            }
                        }
                        if (!oppName.isEmpty() || !score.isEmpty()) {
                            formList.add(new TeamFormMatch(mId, oppName, oppLogo, score, result, atVs, dateLabel, lgName));
                        }
                    }
                }

                boolean isHome;
                if (!fTeamId.isEmpty() || !fTeamName.isEmpty()) {
                    isHome = isHomeTeamMatch(fTeamId, fTeamName, summaryHomeTeamId, summaryAwayTeamId,
                            match.getHomeTeamName(), match.getHomeTeamShortName());
                } else {
                    isHome = (i == 0);
                }
                if (isHome) {
                    match.setHomeLastFive(formList);
                } else {
                    match.setAwayLastFive(formList);
                }
            }
        }

        return match;
    }

    /**
     * Fetches a club's recent results and upcoming fixtures in parallel for TeamDetailActivity.
     */
    public void fetchTeamMatches(String leagueId, String teamId, boolean forceRefresh,
                                 OnDataCallback<TeamScheduleBundle> callback) {
        coordinatorExecutor.execute(() -> {
            try {
                String safeLeague = (leagueId != null && !leagueId.isEmpty() && !MockDataRepository.LEAGUE_ALL.equalsIgnoreCase(leagueId))
                        ? leagueId : "eng.1";
                String resultsUrl = BASE_URL + safeLeague + "/teams/" + teamId + "/schedule";
                String fixturesUrl = BASE_URL + safeLeague + "/teams/" + teamId + "/schedule?fixture=true";

                Future<JsonObject> resFuture = priorityHttpExecutor.submit(() -> {
                    String json = getHttpCached(resultsUrl, TTL_TEAM_SCHEDULE_MS, forceRefresh);
                    return JsonParser.parseString(json).getAsJsonObject();
                });
                Future<JsonObject> fixFuture = priorityHttpExecutor.submit(() -> {
                    String json = getHttpCached(fixturesUrl, TTL_TEAM_SCHEDULE_MS, forceRefresh);
                    return JsonParser.parseString(json).getAsJsonObject();
                });

                JsonObject resRoot = null;
                JsonObject fixRoot = null;
                Exception lastErr = null;
                try { resRoot = resFuture.get(18, TimeUnit.SECONDS); } catch (Exception e) { lastErr = e; }
                try { fixRoot = fixFuture.get(18, TimeUnit.SECONDS); } catch (Exception e) { lastErr = e; }

                if (resRoot == null && fixRoot == null && lastErr != null) {
                    throw lastErr;
                }

                String teamName = "";
                String teamLogo = "";
                String leagueName = resolveVietnameseLeagueName(safeLeague, "");

                JsonObject metaRoot = resRoot != null ? resRoot : fixRoot;
                if (metaRoot != null && metaRoot.has("team") && metaRoot.get("team").isJsonObject()) {
                    JsonObject tObj = metaRoot.getAsJsonObject("team");
                    teamName = safeString(tObj, "displayName", "");
                    teamLogo = extractLogoFromTeam(tObj);
                }

                List<Match> recent = new ArrayList<>();
                if (resRoot != null && resRoot.has("events") && resRoot.get("events").isJsonArray()) {
                    for (JsonElement elem : resRoot.getAsJsonArray("events")) {
                        if (!elem.isJsonObject()) continue;
                        Match m = parseSingleEventObject(elem.getAsJsonObject(), safeLeague, leagueName);
                        if (m != null && (m.isFinished() || m.isLive())) {
                            recent.add(m);
                        }
                    }
                }
                // Sort recent results newest first
                Collections.sort(recent, (m1, m2) -> {
                    Date d1 = TimeUtils.parseIsoDate(m1.getRawDateIso());
                    Date d2 = TimeUtils.parseIsoDate(m2.getRawDateIso());
                    if (d1 != null && d2 != null) return Long.compare(d2.getTime(), d1.getTime());
                    return 0;
                });

                List<Match> upcoming = new ArrayList<>();
                if (fixRoot != null && fixRoot.has("events") && fixRoot.get("events").isJsonArray()) {
                    for (JsonElement elem : fixRoot.getAsJsonArray("events")) {
                        if (!elem.isJsonObject()) continue;
                        Match m = parseSingleEventObject(elem.getAsJsonObject(), safeLeague, leagueName);
                        if (m != null && !m.isFinished()) {
                            upcoming.add(m);
                        }
                    }
                }
                sortMatchesChronologically(upcoming);

                TeamScheduleBundle bundle = new TeamScheduleBundle(teamName, teamLogo, leagueName, recent, upcoming);
                mainHandler.post(() -> callback.onSuccess(bundle));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), null));
            }
        });
    }

    private static Map<String, String> extractStatsMap(JsonObject teamBox) {
        Map<String, String> map = new HashMap<>();
        if (teamBox.has("statistics") && teamBox.get("statistics").isJsonArray()) {
            JsonArray stats = teamBox.getAsJsonArray("statistics");
            for (JsonElement elem : stats) {
                if (!elem.isJsonObject()) continue;
                JsonObject s = elem.getAsJsonObject();
                String name = safeString(s, "name", "");
                String val = safeString(s, "displayValue", "");
                if (!name.isEmpty()) {
                    map.put(name, val);
                }
            }
        }
        return map;
    }

    public static void applyMatchStatus(Match match, JsonObject status, String rawDate) {
        if (match == null || status == null || !status.has("type") || !status.get("type").isJsonObject()) {
            return;
        }
        String displayClock = safeString(status, "displayClock", "");
        JsonObject sType = status.getAsJsonObject("type");
        String state = safeString(sType, "state", "");
        String typeName = safeString(sType, "name", "").toUpperCase(Locale.ROOT);
        String shortDetail = safeString(sType, "shortDetail", "").trim();
        String detail = !shortDetail.isEmpty() ? shortDetail : safeString(sType, "detail", "").trim();

        if (typeName.contains("POSTPONED")) {
            match.setLive(false);
            match.setFinished(false);
            match.setStatusDetail("HOÃN");
            return;
        }
        if (typeName.contains("CANCELED") || typeName.contains("CANCELLED")) {
            match.setLive(false);
            match.setFinished(false);
            match.setStatusDetail("HỦY");
            return;
        }

        boolean isLive = "in".equalsIgnoreCase(state);
        boolean isPost = "post".equalsIgnoreCase(state);
        match.setLive(isLive);
        match.setFinished(isPost);

        if (isLive) {
            if (typeName.contains("HALFTIME") || "HT".equalsIgnoreCase(shortDetail)) {
                match.setStatusDetail("HT");
            } else {
                match.setStatusDetail(!displayClock.isEmpty() ? displayClock : (!shortDetail.isEmpty() ? shortDetail : "Đang đá"));
            }
        } else if (isPost) {
            if (typeName.contains("PEN") || shortDetail.toUpperCase(Locale.ROOT).contains("PEN")) {
                match.setStatusDetail("PEN");
            } else if (typeName.contains("AET") || shortDetail.toUpperCase(Locale.ROOT).contains("AET")) {
                match.setStatusDetail("AET");
            } else {
                match.setStatusDetail("KẾT THÚC");
            }
        } else {
            String vnTime = TimeUtils.formatIsoToVietnamTimeOnly(rawDate);
            match.setStatusDetail(!vnTime.isEmpty() ? vnTime : (!detail.isEmpty() ? detail : "--:--"));
        }
    }

    private static double parseDoubleSafe(String value) {
        if (value == null) return 0;
        String cleaned = value.replace("%", "").trim();
        if (cleaned.isEmpty()) return 0;
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void addStatComparison(List<MatchStatItem> list, String displayName, String statKey, String suffix,
                                          Map<String, String> homeMap, Map<String, String> awayMap, boolean isPercent) {
        String hValStr = getOrDefaultCompat(homeMap, statKey, "0");
        String aValStr = getOrDefaultCompat(awayMap, statKey, "0");

        double hVal = parseDoubleSafe(hValStr);
        double aVal = parseDoubleSafe(aValStr);

        int hPct = 50, aPct = 50;
        double sum = hVal + aVal;
        if (sum > 0) {
            hPct = (int) Math.round((hVal / sum) * 100);
            aPct = 100 - hPct;
        }

        String hDisp = hValStr + (isPercent && !hValStr.contains("%") ? suffix : "");
        String aDisp = aValStr + (isPercent && !aValStr.contains("%") ? suffix : "");

        list.add(new MatchStatItem(displayName, hDisp, aDisp, hPct, aPct));
    }

    private static boolean isHomeTeamMatch(String eventTeamId, String eventTeamName,
                                           String homeTeamId, String awayTeamId,
                                           String homeTeamName, String homeTeamShortName) {
        if (eventTeamId != null && !eventTeamId.isEmpty()) {
            if (eventTeamId.equals(homeTeamId)) return true;
            if (eventTeamId.equals(awayTeamId)) return false;
        }
        if (eventTeamName != null && !eventTeamName.isEmpty()) {
            if (homeTeamName != null && eventTeamName.equalsIgnoreCase(homeTeamName)) return true;
            if (homeTeamShortName != null && eventTeamName.equalsIgnoreCase(homeTeamShortName)) return true;
        }
        return false;
    }

    private static String extractLogoFromTeam(JsonObject teamObj) {
        String direct = safeString(teamObj, "logo", "");
        if (!direct.isEmpty()) return direct;
        if (teamObj.has("logos") && teamObj.get("logos").isJsonArray()) {
            JsonArray logos = teamObj.getAsJsonArray("logos");
            if (logos.size() > 0 && logos.get(0).isJsonObject()) {
                return safeString(logos.get(0).getAsJsonObject(), "href", "");
            }
        }
        return "";
    }

    private static String getOrDefaultCompat(Map<String, String> map, String key, String defaultVal) {
        String val = map.get(key);
        return val != null ? val : defaultVal;
    }

    private static JsonObject safeObject(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return null;
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonObject()) return null;
        return el.getAsJsonObject();
    }

    private static String safeString(JsonObject obj, String key, String defaultVal) {
        if (obj == null || !obj.has(key)) return defaultVal;
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return defaultVal;
        return el.getAsString();
    }

    private static int safeInt(JsonObject obj, String key, int defaultVal) {
        if (obj == null || !obj.has(key)) return defaultVal;
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return defaultVal;
        try {
            return (int) Math.round(el.getAsDouble());
        } catch (Exception e) {
            return defaultVal;
        }
    }

    private static boolean safeBool(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return false;
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return false;
        try {
            return el.getAsBoolean();
        } catch (Exception e) {
            return false;
        }
    }
}

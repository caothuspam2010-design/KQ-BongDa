package com.kqbongda.live.data;

import com.kqbongda.live.model.League;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Provides the supported leagues catalog for KQ Bóng Đá Pro v2.0.
 */
public class MockDataRepository {

    public static final String LEAGUE_ALL = "all";

    private static final Set<String> KNOCKOUT_LEAGUE_IDS = new HashSet<>(Arrays.asList(
            "eng.fa", "eng.league_cup", "esp.copa_del_rey", "ita.coppa_italia", "ger.dfb_pokal"
    ));

    /**
     * All concrete leagues supported for scoreboards & schedules.
     */
    public static List<League> getLeagues() {
        List<League> list = new ArrayList<>();
        list.add(new League("eng.1", "Ngoại Hạng Anh", "Premier League", "Anh", "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png"));
        list.add(new League("uefa.champions", "Cúp C1 Châu Âu", "UEFA Champions League", "Châu Âu", "https://a.espncdn.com/i/leaguelogos/soccer/500/2.png"));
        list.add(new League("esp.1", "La Liga", "Spanish LALIGA", "Tây Ban Nha", "https://a.espncdn.com/i/leaguelogos/soccer/500/15.png"));
        list.add(new League("ita.1", "Serie A", "Italian Serie A", "Ý", "https://a.espncdn.com/i/leaguelogos/soccer/500/12.png"));
        list.add(new League("ger.1", "Bundesliga", "German Bundesliga", "Đức", "https://a.espncdn.com/i/leaguelogos/soccer/500/10.png"));
        list.add(new League("fra.1", "Ligue 1", "French Ligue 1", "Pháp", "https://a.espncdn.com/i/leaguelogos/soccer/500/9.png"));
        list.add(new League("uefa.europa", "Cúp C2 Châu Âu", "UEFA Europa League", "Châu Âu", "https://a.espncdn.com/i/leaguelogos/soccer/500/2004.png"));
        list.add(new League("uefa.europa.conf", "Cúp C3 Châu Âu", "UEFA Conference League", "Châu Âu", "https://a.espncdn.com/i/leaguelogos/soccer/500/20296.png"));
        list.add(new League("eng.fa", "Cúp FA", "English FA Cup", "Anh", "https://a.espncdn.com/i/leaguelogos/soccer/500/24.png"));
        list.add(new League("eng.league_cup", "Carabao Cup", "English Carabao Cup", "Anh", "https://a.espncdn.com/i/leaguelogos/soccer/500/41.png"));
        list.add(new League("esp.copa_del_rey", "Cúp Nhà Vua", "Spanish Copa del Rey", "Tây Ban Nha", "https://a.espncdn.com/i/leaguelogos/soccer/500/80.png"));
        list.add(new League("ita.coppa_italia", "Coppa Italia", "Coppa Italia", "Ý", "https://a.espncdn.com/i/leaguelogos/soccer/500/2192.png"));
        list.add(new League("ger.dfb_pokal", "Cúp QG Đức", "DFB-Pokal", "Đức", "https://a.espncdn.com/i/leaguelogos/soccer/500/2061.png"));
        list.add(new League("ksa.1", "Saudi Pro League", "Saudi Pro League", "Ả Rập Xê Út", "https://a.espncdn.com/i/leaguelogos/soccer/500/2488.png"));
        list.add(new League("usa.1", "MLS", "Major League Soccer", "Mỹ", "https://a.espncdn.com/i/leaguelogos/soccer/500/19.png"));
        list.add(new League("fifa.world", "World Cup", "FIFA World Cup", "Quốc tế", "https://a.espncdn.com/i/leaguelogos/soccer/500/4.png"));
        return list;
    }

    /**
     * Leagues shown on Tab 1 (Matches), led by the virtual "Tất cả giải" overview chip.
     */
    public static List<League> getMatchTabLeagues() {
        List<League> list = new ArrayList<>();
        list.add(new League(LEAGUE_ALL, "Tất cả giải", "All Leagues", "Tổng hợp", ""));
        list.addAll(getLeagues());
        return list;
    }

    /**
     * Leagues that have league tables for Tab 2 (Standings).
     */
    public static List<League> getStandingsLeagues() {
        List<League> list = new ArrayList<>();
        for (League l : getLeagues()) {
            if (!isKnockoutCup(l.getId())) {
                list.add(l);
            }
        }
        return list;
    }

    public static boolean isKnockoutCup(String leagueId) {
        return leagueId != null && KNOCKOUT_LEAGUE_IDS.contains(leagueId.toLowerCase(java.util.Locale.ROOT));
    }

    public static League findLeagueById(String leagueId) {
        if (leagueId == null) return null;
        for (League league : getLeagues()) {
            if (leagueId.equalsIgnoreCase(league.getId())) {
                return league;
            }
        }
        return null;
    }
}

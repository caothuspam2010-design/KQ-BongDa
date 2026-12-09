package com.kqbongda.live.data;

import com.kqbongda.live.model.League;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides the supported leagues catalog for KQ Bóng Đá.
 */
public class MockDataRepository {

    public static List<League> getLeagues() {
        List<League> list = new ArrayList<>();
        list.add(new League("eng.1", "Ngoại Hạng Anh", "Premier League", "Anh", "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png"));
        list.add(new League("uefa.champions", "Cúp C1 Châu Âu", "UEFA Champions League", "Châu Âu", "https://a.espncdn.com/i/leaguelogos/soccer/500/2.png"));
        list.add(new League("esp.1", "La Liga", "Spanish LALIGA", "Tây Ban Nha", "https://a.espncdn.com/i/leaguelogos/soccer/500/15.png"));
        list.add(new League("ita.1", "Serie A", "Italian Serie A", "Ý", "https://a.espncdn.com/i/leaguelogos/soccer/500/12.png"));
        list.add(new League("ger.1", "Bundesliga", "German Bundesliga", "Đức", "https://a.espncdn.com/i/leaguelogos/soccer/500/10.png"));
        list.add(new League("fra.1", "Ligue 1", "French Ligue 1", "Pháp", "https://a.espncdn.com/i/leaguelogos/soccer/500/9.png"));
        list.add(new League("uefa.europa", "Cúp C2 Châu Âu", "UEFA Europa League", "Châu Âu", "https://a.espncdn.com/i/leaguelogos/soccer/500/2004.png"));
        list.add(new League("eng.fa", "Cúp FA", "English FA Cup", "Anh", "https://a.espncdn.com/i/leaguelogos/soccer/500/24.png"));
        return list;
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

package com.kqbongda.live;

import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.ResponseCache;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Regression test ensuring that "All Leagues" fan-out never deadlocks the executor
 * and never blocks concurrent league schedule fetching.
 */
public class ExecutorDeadlockRegressionTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void allLeaguesFanOutAndConcurrentScheduleCompleteWithoutDeadlock() throws Exception {
        ResponseCache cache = ResponseCache.getInstance();
        cache.initWithDir(tempFolder.newFolder("deadlock_cache"));
        cache.clearAll();

        // Build deterministic future/past timestamps relative to now
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        long now = System.currentTimeMillis();
        String pastIso = iso.format(new Date(now - 24L * 60 * 60 * 1000));
        String futureLateIso = iso.format(new Date(now + 48L * 60 * 60 * 1000));
        String futureEarlyIso = iso.format(new Date(now + 12L * 60 * 60 * 1000));

        String scheduleJson = "{\"leagues\":[{\"name\":\"English Premier League\"}],\"events\":["
                + "{\"id\":\"m_past\",\"date\":\"" + pastIso + "\",\"status\":{\"type\":{\"state\":\"post\",\"name\":\"STATUS_FINAL\",\"shortDetail\":\"FT\"}},"
                + "\"competitions\":[{\"competitors\":[{\"homeAway\":\"home\",\"score\":\"2\",\"team\":{\"id\":\"1\",\"displayName\":\"Arsenal\"}},{\"homeAway\":\"away\",\"score\":\"0\",\"team\":{\"id\":\"2\",\"displayName\":\"Chelsea\"}}]}]},"
                + "{\"id\":\"m_late\",\"date\":\"" + futureLateIso + "\",\"status\":{\"type\":{\"state\":\"pre\",\"name\":\"STATUS_SCHEDULED\",\"shortDetail\":\"Sched\"}},"
                + "\"competitions\":[{\"competitors\":[{\"homeAway\":\"home\",\"score\":\"\",\"team\":{\"id\":\"3\",\"displayName\":\"Liverpool\"}},{\"homeAway\":\"away\",\"score\":\"\",\"team\":{\"id\":\"4\",\"displayName\":\"Everton\"}}]}]},"
                + "{\"id\":\"m_early\",\"date\":\"" + futureEarlyIso + "\",\"status\":{\"type\":{\"state\":\"pre\",\"name\":\"STATUS_SCHEDULED\",\"shortDetail\":\"Sched\"}},"
                + "\"competitions\":[{\"competitors\":[{\"homeAway\":\"home\",\"score\":\"\",\"team\":{\"id\":\"5\",\"displayName\":\"Man City\"}},{\"homeAway\":\"away\",\"score\":\"\",\"team\":{\"id\":\"6\",\"displayName\":\"Tottenham\"}}]}]}"
                + "]}";

        // Pre-seed cache for all leagues so the test exercises the exact executor fan-out
        // deterministically without depending on external network latency.
        String emptyJson = "{\"leagues\":[{\"name\":\"Test\"}],\"events\":[]}";
        String base = "https://site.web.api.espn.com/apis/site/v2/sports/soccer/";
        String today = com.kqbongda.live.util.TimeUtils.getVietnamTodayYYYYMMDD();
        String prev = com.kqbongda.live.util.TimeUtils.addDaysToYYYYMMDD(today, -1);

        for (com.kqbongda.live.model.League lg : com.kqbongda.live.data.MockDataRepository.getLeagues()) {
            cache.put(base + lg.getId() + "/scoreboard?dates=" + today, emptyJson);
            cache.put(base + lg.getId() + "/scoreboard?dates=" + prev, emptyJson);
        }
        for (int m = 0; m <= 2; m++) {
            String ym = com.kqbongda.live.util.TimeUtils.getVietnamMonthYYYYMM(m);
            cache.put(base + "eng.1/scoreboard?dates=" + ym, m == 0 ? scheduleJson : emptyJson);
        }
        cache.put(base + "eng.1/scoreboard", emptyJson);

        // Run "All Leagues" fan-out AND "League Schedule" fetch concurrently
        CountDownLatch latch = new CountDownLatch(2);
        AtomicReference<List<Match>> allRef = new AtomicReference<>();
        AtomicReference<List<Match>> schedRef = new AtomicReference<>();
        AtomicReference<Throwable> errorRef = new AtomicReference<>();

        Thread allThread = new Thread(() -> {
            try {
                allRef.set(FootballApiClient.getInstance().fetchTodayTopMatchesSync(16, false));
            } catch (Throwable t) {
                errorRef.compareAndSet(null, t);
            } finally {
                latch.countDown();
            }
        });
        Thread schedThread = new Thread(() -> {
            try {
                schedRef.set(FootballApiClient.getInstance().fetchLeagueScheduleSync("eng.1", false));
            } catch (Throwable t) {
                errorRef.compareAndSet(null, t);
            } finally {
                latch.countDown();
            }
        });

        allThread.start();
        schedThread.start();

        assertTrue("Executor deadlocked during concurrent All-Leagues fan-out and Schedule fetch",
                latch.await(5, TimeUnit.SECONDS));
        assertNull("Unexpected exception during concurrent fetch", errorRef.get());
        assertNotNull(allRef.get());

        List<Match> schedule = schedRef.get();
        assertNotNull(schedule);
        assertEquals("Should include only upcoming matches and skip finished match", 2, schedule.size());
        assertEquals("m_early", schedule.get(0).getId());
        assertEquals("m_late", schedule.get(1).getId());
    }
}

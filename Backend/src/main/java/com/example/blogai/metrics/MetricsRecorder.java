package com.example.blogai.metrics;

import com.example.blogai.metrics.MetricsSample.CounterDelta;
import com.example.blogai.metrics.MetricsSample.TimerDelta;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Samples the same MeterRegistry that {@code /actuator/prometheus} exports, so the admin Metrics tab can draw
 * charts without Grafana. Each sample stores the change since the previous one; samples live in memory for
 * {@code app.metrics.retention} and are lost on restart (Grafana Cloud keeps the long history).
 */
@Slf4j
@Component
public class MetricsRecorder {

    /** Timers kept per tag set (uri/method/status, feature/outcome), with a coarse latency histogram. */
    static final Set<String> TIMERS = Set.of("http.server.requests", "codequill.ai.requests");

    /** Counters kept per tag set. */
    static final Set<String> COUNTERS = Set.of(
            "codequill.moderation.verdicts", "codequill.auth.logins", "codequill.rate.limited");

    /** Gauge key → how to read it (summed over the meters that match). */
    static final Map<String, GaugeSource> GAUGES = gauges();

    /**
     * Upper bounds (seconds) of the coarse histogram kept per sample. Micrometer's percentile histogram has
     * ~70 buckets; keeping 13 per sample bounds the memory and is close enough for p50/p95/p99.
     */
    static final double[] LATENCY_BOUNDS = {0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5, 10, 30, 60};

    private final MeterRegistry registry;
    private final Duration interval;
    private final Duration retention;

    private final Deque<MetricsSample> samples = new ArrayDeque<>();
    private final Map<Meter.Id, Previous> previous = new HashMap<>();
    private long lastSampleMs;
    private long firstSampleMs;

    public MetricsRecorder(MeterRegistry registry,
                           @Value("${app.metrics.sample-interval:PT30S}") Duration interval,
                           @Value("${app.metrics.retention:PT24H}") Duration retention) {
        this.registry = registry;
        this.interval = interval;
        this.retention = retention;
    }

    @Scheduled(initialDelayString = "${app.metrics.sample-interval:PT30S}",
            fixedDelayString = "${app.metrics.sample-interval:PT30S}")
    public void scheduledSample() {
        try {
            sample(System.currentTimeMillis());
        } catch (RuntimeException e) {
            log.warn("Metrics sample failed", e);
        }
    }

    /** Takes one sample; the first call only records the starting totals. */
    synchronized void sample(long nowMs) {
        List<TimerDelta> timers = new ArrayList<>();
        List<CounterDelta> counters = new ArrayList<>();
        boolean primed = lastSampleMs > 0;

        for (Meter meter : registry.getMeters()) {
            String name = meter.getId().getName();
            if (meter instanceof Timer timer && TIMERS.contains(name)) {
                TimerDelta d = timerDelta(timer);
                if (primed && d != null) timers.add(d);
            } else if (meter instanceof Counter counter && COUNTERS.contains(name)) {
                double total = counter.count();
                Previous prev = previous.put(meter.getId(), new Previous(0, total, null));
                double delta = total - (prev == null ? 0 : prev.total);
                // a meter first seen after priming started at zero during this interval
                if (primed && delta > 0) counters.add(new CounterDelta(meter.getId(), delta));
            }
        }

        Map<String, Double> gauges = new LinkedHashMap<>();
        GAUGES.forEach((key, source) -> {
            Double v = source.read(registry);
            if (v != null) gauges.put(key, v);
        });

        if (primed) {
            samples.addLast(new MetricsSample(nowMs, (nowMs - lastSampleMs) / 1000.0, gauges, timers, counters));
        } else {
            firstSampleMs = nowMs;
        }
        lastSampleMs = nowMs;
        long oldest = nowMs - retention.toMillis();
        while (!samples.isEmpty() && samples.peekFirst().epochMs() < oldest) samples.removeFirst();
    }

    private TimerDelta timerDelta(Timer timer) {
        HistogramSnapshot snap = timer.takeSnapshot();
        long count = snap.count();
        double total = snap.total(TimeUnit.SECONDS);
        long[] cumulative = coarse(snap.histogramCounts());
        Previous prev = previous.put(timer.getId(), new Previous(count, total, cumulative));

        long dCount = count - (prev == null ? 0 : prev.count);
        if (dCount <= 0) return null; // nothing new (or the meter was reset)
        long[] dBuckets = null;
        if (cumulative != null) {
            dBuckets = new long[cumulative.length];
            for (int i = 0; i < cumulative.length; i++) {
                long before = prev == null || prev.cumulative == null ? 0 : prev.cumulative[i];
                dBuckets[i] = Math.min(dCount, Math.max(0, cumulative[i] - before));
            }
        }
        return new TimerDelta(timer.getId(), dCount, Math.max(0, total - (prev == null ? 0 : prev.total)), dBuckets);
    }

    /** Folds Micrometer's cumulative buckets into {@link #LATENCY_BOUNDS}: count ≤ each bound. */
    static long[] coarse(CountAtBucket[] buckets) {
        if (buckets == null || buckets.length == 0) return null;
        long[] out = new long[LATENCY_BOUNDS.length];
        int j = 0;
        long last = 0;
        for (int i = 0; i < LATENCY_BOUNDS.length; i++) {
            while (j < buckets.length && buckets[j].bucket(TimeUnit.SECONDS) <= LATENCY_BOUNDS[i] * 1.000001) {
                last = (long) buckets[j].count();
                j++;
            }
            out[i] = last;
        }
        return out;
    }

    /** Samples newer than {@code sinceMs}, oldest first. */
    synchronized List<MetricsSample> since(long sinceMs) {
        List<MetricsSample> out = new ArrayList<>();
        for (MetricsSample s : samples) if (s.epochMs() > sinceMs) out.add(s);
        return out;
    }

    /** When collection started (the first, priming sample), or 0 before it. */
    synchronized long collectingSinceMs() {
        return firstSampleMs;
    }

    long intervalSeconds() {
        return interval.toSeconds();
    }

    private record Previous(long count, double total, long[] cumulative) {
    }

    @FunctionalInterface
    interface GaugeSource {
        Double read(MeterRegistry registry);
    }

    private static Map<String, GaugeSource> gauges() {
        Map<String, GaugeSource> g = new LinkedHashMap<>();
        g.put("wsSessions", sum("codequill.ws.sessions", m -> true));
        g.put("dbActive", sum("hikaricp.connections.active", m -> true));
        g.put("dbMax", sum("hikaricp.connections.max", m -> true));
        g.put("heapUsed", sum("jvm.memory.used", m -> "heap".equals(m.getId().getTag("area"))));
        g.put("heapMax", sum("jvm.memory.max", m -> "heap".equals(m.getId().getTag("area"))));
        g.put("processCpu", sum("process.cpu.usage", m -> true));
        g.put("systemCpu", sum("system.cpu.usage", m -> true));
        g.put("threads", sum("jvm.threads.live", m -> true));
        return g;
    }

    /** Sum of the gauges with this name that pass the filter; null when there are none. */
    private static GaugeSource sum(String name, Predicate<Gauge> filter) {
        return registry -> {
            double total = 0;
            boolean any = false;
            for (Gauge gauge : registry.find(name).gauges()) {
                if (!filter.test(gauge)) continue;
                double v = gauge.value();
                if (Double.isNaN(v) || v < 0) continue; // -1 = "undefined" for jvm.memory.max
                total += v;
                any = true;
            }
            return any ? total : null;
        };
    }
}

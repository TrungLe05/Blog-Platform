package com.example.blogai.metrics;

import io.micrometer.core.instrument.Meter;

import java.util.List;
import java.util.Map;

/**
 * What changed in the MeterRegistry during one sample interval (the in-app copy of what Prometheus scrapes).
 * Timers and counters hold deltas since the previous sample and only appear when something happened.
 *
 * @param epochMs         when the sample was taken
 * @param intervalSeconds how much time its deltas cover
 * @param gauges          current values, summed over tags (see {@link MetricsRecorder#GAUGES})
 */
record MetricsSample(long epochMs, double intervalSeconds, Map<String, Double> gauges,
                     List<TimerDelta> timers, List<CounterDelta> counters) {

    /**
     * @param cumulative count of values ≤ each of {@link MetricsRecorder#LATENCY_BOUNDS} during the interval,
     *                   or null when the timer publishes no histogram
     */
    record TimerDelta(Meter.Id id, long count, double totalSeconds, long[] cumulative) {
    }

    record CounterDelta(Meter.Id id, double count) {
    }
}

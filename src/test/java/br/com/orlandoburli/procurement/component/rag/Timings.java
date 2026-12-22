package br.com.orlandoburli.procurement.component.rag;

import java.time.Duration;
import java.util.List;

/** How the report prints durations. */
final class Timings {

    private Timings() {
    }

    static Duration median(List<Duration> times) {
        return times.stream().sorted().toList().get(times.size() / 2);
    }

    static String seconds(Duration time) {
        return "%.2f s".formatted(time.toMillis() / 1000.0);
    }
}

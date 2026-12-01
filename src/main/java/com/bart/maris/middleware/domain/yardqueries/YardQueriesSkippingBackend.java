package com.bart.maris.middleware.domain.yardqueries;

import com.bart.maris.rules.Backend;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A backend that does not call the given programs: they answer with the records they were sent, so nothing changes (only
 * for the read-only live tests, which must never run the programs that write MARIS's report work tables).
 */
final class YardQueriesSkippingBackend implements Backend {
    private final Backend backend;
    private final Set<String> skipped;

    YardQueriesSkippingBackend(Backend backend, Set<String> skipped) {
        this.backend = backend;
        this.skipped = skipped.stream().map(s -> s.toUpperCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
    }

    @Override
    public Map<String, Map<String, Object>> call(String program, Map<String, Map<String, Object>> records) {
        if (skipped.contains(program.toUpperCase(Locale.ROOT))) return records;
        return backend.call(program, records);
    }
}

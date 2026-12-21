package com.swapnil.portfolioai.operations;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

// One bounded map per application instance. No background timer is required.
final class MinuteBudget {
    private final Clock clock;
    private final int limit;
    private final int capacity;
    private final int globalLimit;
    private final Map<String, Integer> counts = new HashMap<>();
    private long window = Long.MIN_VALUE;
    private int total;

    MinuteBudget(Clock clock, int limit, int capacity, int globalLimit) {
        if (limit < 1 || capacity < 1 || globalLimit < 1) {
            throw new IllegalArgumentException("Request limits and capacity must be positive");
        }
        this.clock = clock;
        this.limit = limit;
        this.capacity = capacity;
        this.globalLimit = globalLimit;
    }

    // Returns zero if allowed, or the seconds until the next window.
    synchronized int tryAcquire(String address) {
        long seconds = clock.instant().getEpochSecond();
        long current = Math.floorDiv(seconds, 60L);
        if (current != window) {
            counts.clear();
            total = 0;
            window = current;
        }
        int used = counts.getOrDefault(address, 0);
        if (total >= globalLimit || used >= limit || (used == 0 && counts.size() >= capacity)) {
            return 60 - Math.floorMod(seconds, 60);
        }
        counts.put(address, used + 1);
        total++;
        return 0;
    }
}

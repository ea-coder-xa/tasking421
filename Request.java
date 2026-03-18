package com.loadbalancer;

import java.util.Random;
import java.util.UUID;

/**
 * Represents a mock request to be processed by a server.
 */
public class Request {
    private final String id;
    private final RequestType type;
    private final long createdTime;

    public Request(RequestType type) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.type = type;
        this.createdTime = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public RequestType getType() {
        return type;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    /**
     * Calculates the response time for this request on the given server.
     * Uses the server's base response time multiplied by the performance multiplier.
     */
    public long calculateResponseTime(Server server, PerformanceMultiplier multipliers) {
        double multiplier = multipliers.getMultiplier(server.getName(), type.getName());
        return Math.round(server.getBaseResponseTimeMs() * multiplier);
    }

    /**
     * Simulates processing this request on a server.
     * Returns the actual response time in milliseconds.
     */
    public long process(Server server, PerformanceMultiplier multipliers, Random random) {
        long baseTime = calculateResponseTime(server, multipliers);
        
        // Add some random variance (±20%) to simulate real-world conditions
        double variance = 0.8 + (random.nextDouble() * 0.4);
        long actualTime = Math.round(baseTime * variance);
        
        // Ensure minimum response time of 1ms
        return Math.max(1, actualTime);
    }

    @Override
    public String toString() {
        return String.format("Request{id='%s', type=%s}", id, type);
    }
}

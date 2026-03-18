package com.loadbalancer;

import java.util.HashMap;
import java.util.Map;

/**
 * Stores performance multipliers for server-request type pairs.
 * A multiplier < 1.0 means the server handles that request type faster than base.
 * A multiplier > 1.0 means the server handles that request type slower than base.
 */
public class PerformanceMultiplier {
    private final Map<String, Double> multipliers;

    public PerformanceMultiplier() {
        this.multipliers = new HashMap<>();
    }

    /**
     * Adds or updates a performance multiplier for a server-request type pair.
     */
    public void addMultiplier(String serverName, String requestType, double multiplier) {
        String key = buildKey(serverName, requestType);
        multipliers.put(key, multiplier);
    }

    /**
     * Gets the performance multiplier for a server-request type pair.
     * Returns 1.0 (no change) if no specific multiplier is defined.
     */
    public double getMultiplier(String serverName, String requestType) {
        String key = buildKey(serverName, requestType);
        return multipliers.getOrDefault(key, 1.0);
    }

    /**
     * Checks if a specific multiplier exists for the pair.
     */
    public boolean hasMultiplier(String serverName, String requestType) {
        return multipliers.containsKey(buildKey(serverName, requestType));
    }

    private String buildKey(String serverName, String requestType) {
        return serverName + "::" + requestType;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("PerformanceMultipliers{\n");
        for (Map.Entry<String, Double> entry : multipliers.entrySet()) {
            sb.append("  ").append(entry.getKey()).append(" -> ").append(entry.getValue()).append("\n");
        }
        sb.append("}");
        return sb.toString();
    }
}

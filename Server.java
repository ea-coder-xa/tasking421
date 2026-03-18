package com.loadbalancer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a server in the load balancer pool.
 * Thread-safe for concurrent request processing.
 */
public class Server {
    private final String name;
    private final int maxConcurrentConnections;
    private final int baseResponseTimeMs;
    private final double priorityWeight;
    
    private final AtomicInteger currentConnections = new AtomicInteger(0);
    private final AtomicInteger peakConnections = new AtomicInteger(0);
    private final AtomicInteger totalRequests = new AtomicInteger(0);
    private final AtomicLong totalResponseTime = new AtomicLong(0);
    
    // Per-request-type statistics (thread-safe map)
    private final ConcurrentHashMap<RequestType, RequestTypeStats> requestTypeStats = new ConcurrentHashMap<>();

    public Server(String name, int maxConcurrentConnections, int baseResponseTimeMs, double priorityWeight) {
        this.name = name;
        this.maxConcurrentConnections = maxConcurrentConnections;
        this.baseResponseTimeMs = baseResponseTimeMs;
        this.priorityWeight = priorityWeight;
    }

    public String getName() {
        return name;
    }

    public int getMaxConcurrentConnections() {
        return maxConcurrentConnections;
    }

    public int getBaseResponseTimeMs() {
        return baseResponseTimeMs;
    }

    public double getPriorityWeight() {
        return priorityWeight;
    }

    public int getCurrentConnections() {
        return currentConnections.get();
    }

    public int getTotalRequests() {
        return totalRequests.get();
    }

    public long getTotalResponseTime() {
        return totalResponseTime.get();
    }

    public double getUtilization() {
        if (maxConcurrentConnections == 0) return 0;
        return (getPeakConnections() / (double) maxConcurrentConnections) * 100;
    }

    public int getPeakConnections() {
        return peakConnections.get();
    }

    public double getAverageResponseTime() {
        int count = totalRequests.get();
        if (count == 0) return 0;
        return totalResponseTime.get() / (double) count;
    }

    /**
     * Gets the number of requests of a specific type handled by this server.
     */
    public int getRequestCountByType(RequestType type) {
        RequestTypeStats stats = requestTypeStats.get(type);
        return stats != null ? stats.getCount() : 0;
    }

    /**
     * Gets the average response time for a specific request type.
     */
    public double getAverageResponseTimeByType(RequestType type) {
        RequestTypeStats stats = requestTypeStats.get(type);
        if (stats == null || stats.getCount() == 0) return 0;
        return stats.getTotalResponseTime() / (double) stats.getCount();
    }

    /**
     * Gets all request type statistics for this server.
     */
    public Map<RequestType, RequestTypeStats> getRequestTypeStats() {
        return new ConcurrentHashMap<>(requestTypeStats);
    }

    /**
     * Attempts to acquire a connection slot for this server.
     * @return true if connection was acquired, false if at max capacity
     */
    public boolean tryAcquireConnection() {
        while (true) {
            int current = currentConnections.get();
            if (current >= maxConcurrentConnections) {
                return false;
            }
            int newValue = current + 1;
            if (currentConnections.compareAndSet(current, newValue)) {
                updatePeakConnections(newValue);
                return true;
            }
        }
    }

    private void updatePeakConnections(int currentValue) {
        peakConnections.getAndUpdate(prev -> Math.max(prev, currentValue));
    }

    /**
     * Releases a connection slot.
     */
    public void releaseConnection() {
        currentConnections.decrementAndGet();
    }

    /**
     * Records a completed request with its response time and request type.
     * Thread-safe for concurrent calls.
     */
    public void recordRequest(RequestType requestType, long responseTimeMs) {
        totalRequests.incrementAndGet();
        totalResponseTime.addAndGet(responseTimeMs);
        
        // Record per-request-type stats (thread-safe)
        requestTypeStats.compute(requestType, (type, stats) -> {
            if (stats == null) {
                stats = new RequestTypeStats();
            }
            stats.addRequest(responseTimeMs);
            return stats;
        });
    }

    /**
     * Resets all statistics for a new simulation.
     * Thread-safe operation.
     */
    public void resetStats() {
        totalRequests.set(0);
        totalResponseTime.set(0);
        peakConnections.set(0);
        currentConnections.set(0);
        requestTypeStats.clear();
    }

    @Override
    public String toString() {
        return String.format("Server{name='%s', maxConn=%d, baseRT=%dms, weight=%.2f, current=%d, util=%.1f%%, totalReq=%d}",
                name, maxConcurrentConnections, baseResponseTimeMs, priorityWeight,
                currentConnections.get(), getUtilization(), totalRequests.get());
    }

    /**
     * Inner class to hold per-request-type statistics.
     * Thread-safe using atomic counters.
     */
    public static class RequestTypeStats {
        private final AtomicInteger count = new AtomicInteger(0);
        private final AtomicLong totalResponseTime = new AtomicLong(0);

        public void addRequest(long responseTimeMs) {
            count.incrementAndGet();
            totalResponseTime.addAndGet(responseTimeMs);
        }

        public int getCount() {
            return count.get();
        }

        public long getTotalResponseTime() {
            return totalResponseTime.get();
        }

        public double getAverageResponseTime() {
            int c = count.get();
            return c > 0 ? totalResponseTime.get() / (double) c : 0;
        }
    }
}

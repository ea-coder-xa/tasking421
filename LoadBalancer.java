package com.loadbalancer;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Load balancer that distributes requests to a pool of servers.
 * Uses weighted least-connections algorithm with performance multiplier awareness.
 */
public class LoadBalancer {
    private final List<Server> servers;
    private final PerformanceMultiplier performanceMultipliers;
    private final Random random;
    private final List<RequestResult> results;

    public LoadBalancer(List<Server> servers, PerformanceMultiplier performanceMultipliers) {
        this.servers = new ArrayList<>(servers);
        this.performanceMultipliers = performanceMultipliers;
        this.random = new Random();
        this.results = new ArrayList<>();
    }

    public List<Server> getServers() {
        return Collections.unmodifiableList(servers);
    }

    public PerformanceMultiplier getPerformanceMultipliers() {
        return performanceMultipliers;
    }

    /**
     * Selects the best server for a request using weighted least-connections algorithm.
     * Considers:
     * - Current connection load (least connections preferred)
     * - Priority weight (higher weight = more preferred)
     * - Available capacity
     */
    public Server selectServer(Request request) {
        Server bestServer = null;
        double bestScore = Double.MAX_VALUE;

        for (Server server : servers) {
            // Skip if at max capacity
            if (server.getCurrentConnections() >= server.getMaxConcurrentConnections()) {
                continue;
            }

            // Calculate score: lower is better
            // Score = (current_connections / max_connections) / (weight * (1/multiplier))
            // This favors servers with:
            // - Fewer current connections
            // - Higher priority weights
            // - Better performance multipliers for this request type

            double loadRatio = (server.getCurrentConnections() + 1.0) / server.getMaxConcurrentConnections();
            double multiplier = performanceMultipliers.getMultiplier(server.getName(), request.getType().getName());
            
            // Lower multiplier = better performance = lower score
            // Higher weight = more preferred = lower score
            double score = loadRatio / (server.getPriorityWeight() * (1.0 / multiplier));

            if (score < bestScore) {
                bestScore = score;
                bestServer = server;
            }
        }

        // Fallback: if no server found (all at capacity), pick least loaded
        if (bestServer == null) {
            bestServer = servers.stream()
                    .min(Comparator.comparingDouble(s -> 
                            (double) s.getCurrentConnections() / s.getMaxConcurrentConnections()))
                    .orElse(servers.get(0));
        }

        return bestServer;
    }

    /**
     * Processes a single request synchronously.
     */
    public RequestResult processRequest(Request request) {
        Server server = selectServer(request);
        
        // Try to acquire connection
        boolean acquired = server.tryAcquireConnection();
        
        if (!acquired) {
            // Wait briefly and retry
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            server.tryAcquireConnection();
        }

        try {
            // Simulate processing
            long responseTime = request.process(server, performanceMultipliers, random);
            
            // Record metrics (thread-safe, includes per-request-type stats)
            server.recordRequest(request.getType(), responseTime);
            
            RequestResult result = new RequestResult(
                    request.getId(),
                    request.getType(),
                    server.getName(),
                    responseTime
            );
            
            synchronized (results) {
                results.add(result);
            }
            
            return result;
        } finally {
            server.releaseConnection();
        }
    }

    /**
     * Simulates processing multiple requests.
     * @param requests List of requests to process
     * @param concurrentThreads Number of concurrent threads for simulation
     */
    public List<RequestResult> simulate(List<Request> requests, int concurrentThreads) {
        // Reset all server statistics before simulation
        resetStats();
        
        if (concurrentThreads <= 1) {
            // Sequential processing
            for (Request request : requests) {
                processRequest(request);
            }
        } else {
            // Parallel processing
            ExecutorService executor = Executors.newFixedThreadPool(concurrentThreads);
            List<Future<?>> futures = new ArrayList<>();
            
            for (Request request : requests) {
                futures.add(executor.submit(() -> processRequest(request)));
            }
            
            // Wait for all to complete
            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (Exception e) {
                    System.err.println("Error processing request: " + e.getMessage());
                }
            }
            
            executor.shutdown();
        }
        
        return new ArrayList<>(results);
    }

    /**
     * Gets simulation statistics for all servers.
     * Includes per-request-type breakdown.
     */
    public List<ServerStats> getServerStats() {
        List<ServerStats> stats = new ArrayList<>();
        
        for (Server server : servers) {
            stats.add(new ServerStats(
                    server.getName(),
                    server.getTotalRequests(),
                    server.getAverageResponseTime(),
                    server.getUtilization(),
                    server.getMaxConcurrentConnections(),
                    server.getBaseResponseTimeMs(),
                    server.getPriorityWeight(),
                    server.getRequestTypeStats()
            ));
        }
        
        return stats;
    }


    /**
     * Resets all server statistics for a new simulation.
     */
    public void resetStats() {
        for (Server server : servers) {
            server.resetStats();
        }
        results.clear();
    }

    /**
     * Result of processing a single request.
     */
    public static class RequestResult {
        private final String requestId;
        private final RequestType requestType;
        private final String serverName;
        private final long responseTimeMs;

        public RequestResult(String requestId, RequestType requestType, String serverName,
                             long responseTimeMs) {
            this.requestId = requestId;
            this.requestType = requestType;
            this.serverName = serverName;
            this.responseTimeMs = responseTimeMs;
        }

        public String getRequestId() { return requestId; }
        public RequestType getRequestType() { return requestType; }
        public String getServerName() { return serverName; }
        public long getResponseTimeMs() { return responseTimeMs; }

        @Override
        public String toString() {
            return String.format("RequestResult{id='%s', type=%s, server='%s', responseTime=%dms}",
                    requestId, requestType, serverName, responseTimeMs);
        }
    }

    /**
     * Statistics for a server after simulation.
     * Includes per-request-type breakdown.
     */
    public static class ServerStats {
        private final String name;
        private final int totalRequests;
        private final double avgResponseTime;
        private final double utilization;
        private final int maxConcurrentConnections;
        private final int baseResponseTimeMs;
        private final double priorityWeight;
        private final Map<RequestType, Server.RequestTypeStats> requestTypeStats;

        public ServerStats(String name, int totalRequests, double avgResponseTime,
                           double utilization, int maxConcurrentConnections,
                           int baseResponseTimeMs, double priorityWeight,
                           Map<RequestType, Server.RequestTypeStats> requestTypeStats) {
            this.name = name;
            this.totalRequests = totalRequests;
            this.avgResponseTime = avgResponseTime;
            this.utilization = utilization;
            this.maxConcurrentConnections = maxConcurrentConnections;
            this.baseResponseTimeMs = baseResponseTimeMs;
            this.priorityWeight = priorityWeight;
            this.requestTypeStats = requestTypeStats != null ? 
                    new HashMap<>(requestTypeStats) : new HashMap<>();
        }

        public String getName() { return name; }
        public int getTotalRequests() { return totalRequests; }
        public double getAvgResponseTime() { return avgResponseTime; }
        public double getUtilization() { return utilization; }
        public int getMaxConcurrentConnections() { return maxConcurrentConnections; }
        public int getBaseResponseTimeMs() { return baseResponseTimeMs; }
        public double getPriorityWeight() { return priorityWeight; }
        public Map<RequestType, Server.RequestTypeStats> getRequestTypeStats() { 
            return Collections.unmodifiableMap(requestTypeStats); 
        }

        /**
         * Gets the count of requests for a specific type.
         */
        public int getRequestCountByType(RequestType type) {
            Server.RequestTypeStats stats = requestTypeStats.get(type);
            return stats != null ? stats.getCount() : 0;
        }

        /**
         * Gets the average response time for a specific type.
         */
        public double getAvgResponseTimeByType(RequestType type) {
            Server.RequestTypeStats stats = requestTypeStats.get(type);
            if (stats == null || stats.getCount() == 0) return 0;
            return stats.getTotalResponseTime() / (double) stats.getCount();
        }
    }
}

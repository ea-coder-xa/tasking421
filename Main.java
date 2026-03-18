package com.loadbalancer;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Main entry point for the Load Balancer Simulation application.
 */
public class Main {
    private static final String SERVERS_CSV = "data/servers.csv";
    private static final String MULTIPLIERS_CSV = "data/performance_multipliers.csv";
    
    private final List<Server> servers;
    private final PerformanceMultiplier performanceMultipliers;
    private final LoadBalancer loadBalancer;
    private final Scanner scanner;

    public Main() throws IOException {
        // Load configuration
        this.servers = CSVLoader.loadServers(SERVERS_CSV);
        this.performanceMultipliers = CSVLoader.loadPerformanceMultipliers(MULTIPLIERS_CSV);
        this.loadBalancer = new LoadBalancer(servers, performanceMultipliers);
        this.scanner = new Scanner(System.in);
    }

    public void run() {
        printWelcome();
        
        while (true) {
            printMenu();
            int choice = getIntInput("Enter your choice: ", 1, 4);
            
            switch (choice) {
                case 1:
                    runSimulation();
                    break;
                case 2:
                    showServerConfig();
                    break;
                case 3:
                    showPerformanceMultipliers();
                    break;
                case 4:
                    System.out.println("\nExiting Load Balancer Simulator. Goodbye!");
                    return;
            }
        }
    }

    private void printWelcome() {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("        LOAD BALANCER SIMULATION");
        System.out.println("=".repeat(60));
        System.out.println("  Simulate request distribution across server pool");
        System.out.println("=".repeat(60));
    }

    private void printMenu() {
        System.out.println("\n--- Main Menu ---");
        System.out.println("1. Run Simulation");
        System.out.println("2. View Server Configuration");
        System.out.println("3. View Performance Multipliers");
        System.out.println("4. Exit");
    }

    private void runSimulation() {
        System.out.println("\n" + "-".repeat(60));
        System.out.println("SIMULATION SETUP");
        System.out.println("-".repeat(60));

        // Get number of requests
        int numRequests = getIntInput("\nHow many requests to simulate? ", 1, 100000);
        
        // Get request types
        List<RequestType> selectedTypes = selectRequestTypes();
        
        // Get concurrency level
        int concurrentThreads = getIntInput(
                "\nConcurrency level (1=sequential, higher=parallel): ", 1, 100);
        
        // Show setup summary before running
        showSimulationSummary(numRequests, selectedTypes, concurrentThreads);
        
        // Generate requests
        System.out.println("Generating " + numRequests + " requests...");
        List<Request> requests = generateRequests(numRequests, selectedTypes);
        
        // Run simulation
        System.out.println("Running simulation with " + concurrentThreads + " concurrent threads...");
        long startTime = System.currentTimeMillis();
        List<LoadBalancer.RequestResult> results = loadBalancer.simulate(requests, concurrentThreads);
        long simulationTime = System.currentTimeMillis() - startTime;
        
        // Display results
        displayResults(results, simulationTime);
    }

    private List<RequestType> selectRequestTypes() {
        System.out.println("\nAvailable request types:");
        List<RequestType> allTypes = RequestType.getAllTypes();
        for (int i = 0; i < allTypes.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + allTypes.get(i).getName());
        }
        System.out.println("  " + (allTypes.size() + 1) + ". ALL types (random selection)");
        
        while (true) {
            System.out.println("\nEnter request type numbers separated by commas (e.g., 1,3,5)");
            System.out.println("Or enter " + (allTypes.size() + 1) + " for all types.");
            System.out.print("Selection: ");
            
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                System.out.println("Please enter a selection.");
                continue;
            }
            
            if (input.equals(String.valueOf(allTypes.size() + 1))) {
                System.out.println("Selected: ALL request types");
                return allTypes;
            }
            
            // Parse comma-separated choices
            Set<Integer> selections = new LinkedHashSet<>();
            try {
                String[] parts = input.split(",");
                for (String part : parts) {
                    int choice = Integer.parseInt(part.trim());
                    if (choice < 1 || choice > allTypes.size()) {
                        throw new IllegalArgumentException("Invalid choice: " + choice);
                    }
                    selections.add(choice);
                }
                
                if (selections.isEmpty()) {
                    System.out.println("Please select at least one request type.");
                    continue;
                }
                
                List<RequestType> selectedTypes = new ArrayList<>();
                for (Integer choice : selections) {
                    selectedTypes.add(allTypes.get(choice - 1));
                }
                
                System.out.println("Selected: " + selectedTypes.stream()
                        .map(RequestType::getName)
                        .collect(Collectors.joining(", ")));
                
                return selectedTypes;
            } catch (IllegalArgumentException e) {
                System.out.println("Invalid input. Please enter numbers between 1 and " + allTypes.size() + ".");
            }
        }
    }

    private void showSimulationSummary(int numRequests, List<RequestType> selectedTypes, int concurrentThreads) {
        System.out.println("\n" + "-".repeat(60));
        System.out.println("SIMULATION SUMMARY");
        System.out.println("-".repeat(60));
        
        String typeSummary = selectedTypes.size() == RequestType.getAllTypes().size() 
                ? "ALL types" 
                : selectedTypes.stream()
                        .map(RequestType::getName)
                        .collect(Collectors.joining(", "));
        
        System.out.printf("  Requests: %d%n", numRequests);
        System.out.printf("  Request Types: %s%n", typeSummary);
        System.out.printf("  Concurrency Level: %d thread%s%n", 
                concurrentThreads, concurrentThreads == 1 ? "" : "s");
        System.out.println("-".repeat(60));
        System.out.println();
    }

    private List<Request> generateRequests(int count, List<RequestType> types) {
        List<Request> requests = new ArrayList<>();
        Random random = new Random();
        
        for (int i = 0; i < count; i++) {
            RequestType type;
            if (types.size() == 1) {
                type = types.get(0);
            } else {
                type = types.get(random.nextInt(types.size()));
            }
            requests.add(new Request(type));
        }
        
        return requests;
    }

    private void displayResults(List<LoadBalancer.RequestResult> results, long simulationTime) {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("SIMULATION RESULTS");
        System.out.println("=".repeat(60));
        
        // Get server stats
        List<LoadBalancer.ServerStats> serverStats = loadBalancer.getServerStats();
        
        // Calculate totals
        int totalRequests = results.size();
        long totalResponseTime = results.stream()
                .mapToLong(LoadBalancer.RequestResult::getResponseTimeMs)
                .sum();
        double overallAvgResponseTime = totalRequests > 0 ? 
                (double) totalResponseTime / totalRequests : 0;
        
        System.out.println("\n--- Summary ---");
        System.out.printf("  Total Requests Processed: %d%n", totalRequests);
        System.out.printf("  Simulation Time: %d ms%n", simulationTime);
        System.out.printf("  Overall Avg Response Time: %.2f ms%n", overallAvgResponseTime);
        
        // Request distribution by server
        System.out.println("\n--- Request Distribution by Server ---");
        System.out.printf("%-15s %-10s %-10s %-15s %-15s %-15s%n",
                "Server", "Requests", "Avg RT(ms)", "Peak Util", "Max Conn", "Weight");
        System.out.println("-".repeat(80));
        
        int totalDistributed = 0;
        for (LoadBalancer.ServerStats stats : serverStats) {
            int requests = stats.getTotalRequests();
            totalDistributed += requests;
            
            System.out.printf("%-15s %-10d %-10.2f %-14.1f%% %-15d %.2f%n",
                    stats.getName(),
                    requests,
                    stats.getAvgResponseTime(),
                    stats.getUtilization(),
                    stats.getMaxConcurrentConnections(),
                    stats.getPriorityWeight());
        }
        System.out.println("-".repeat(80));
        System.out.printf("%-15s %-10d%n", "TOTAL", totalDistributed);
        
        // Per-server request type breakdown (shows multiplier influence)
        System.out.println("\n--- Per-Server Request Type Breakdown ---");
        System.out.println("  (Shows how multipliers influence request routing)");
        System.out.println();
        
        for (LoadBalancer.ServerStats stats : serverStats) {
            if (stats.getTotalRequests() == 0) continue;
            
            System.out.printf("  %s (Total: %d requests):%n", stats.getName(), stats.getTotalRequests());
            
            // Show breakdown for each request type
            for (RequestType type : RequestType.getAllTypes()) {
                int count = stats.getRequestCountByType(type);
                if (count == 0) continue;
                
                double avgRT = stats.getAvgResponseTimeByType(type);
                double multiplier = performanceMultipliers.getMultiplier(stats.getName(), type.getName());
                double expectedRT = servers.stream()
                        .filter(s -> s.getName().equals(stats.getName()))
                        .findFirst()
                        .map(s -> s.getBaseResponseTimeMs() * multiplier)
                        .orElse(0.0);
                
                String multiplierIndicator = "";
                if (multiplier < 0.8) {
                    multiplierIndicator = " ★ FAST";
                } else if (multiplier > 1.2) {
                    multiplierIndicator = " ▼ SLOW";
                }
                
                System.out.printf("    %-12s: %4d reqs | Avg RT: %6.2f ms | Expected: %6.2f ms | Mult: %.2f%s%n",
                        type.getName(),
                        count,
                        avgRT,
                        expectedRT,
                        multiplier,
                        multiplierIndicator);
            }
            System.out.println();
        }
        
        // Summary: Request type routing analysis
        System.out.println("\n--- Request Type Routing Analysis ---");
        System.out.println("  (Which servers handle each request type best?)");
        System.out.println();
        
        for (RequestType type : RequestType.getAllTypes()) {
            // Find servers that handled this type
            java.util.List<LoadBalancer.ServerStats> serversWithType = serverStats.stream()
                    .filter(s -> s.getRequestCountByType(type) > 0)
                    .sorted((a, b) -> Integer.compare(b.getRequestCountByType(type), a.getRequestCountByType(type)))
                    .collect(Collectors.toList());
            
            if (serversWithType.isEmpty()) continue;
            
            System.out.printf("  %s requests routed to:%n", type.getName());
            for (LoadBalancer.ServerStats s : serversWithType) {
                double multiplier = performanceMultipliers.getMultiplier(s.getName(), type.getName());
                String indicator = multiplier < 1.0 ? " (preferred)" : "";
                System.out.printf("    %-15s: %4d requests (mult: %.2f)%s%n",
                        s.getName(),
                        s.getRequestCountByType(type),
                        multiplier,
                        indicator);
            }
            System.out.println();
        }
        
        // Utilization summary
        System.out.println("\n--- Server Utilization Summary ---");
        for (LoadBalancer.ServerStats stats : serverStats) {
            String bar = createUtilizationBar(stats.getUtilization());
            System.out.printf("  %-15s [%s] %.1f%%%n", 
                    stats.getName(), bar, stats.getUtilization());
        }
        
        System.out.println("\n" + "=".repeat(60));
        System.out.println("Simulation complete!");
        System.out.println("=".repeat(60));
    }

    private String createUtilizationBar(double utilization) {
        int barLength = 20;
        int filled = (int) Math.round(utilization / 100 * barLength);
        filled = Math.max(0, Math.min(barLength, filled));
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < filled; i++) {
            sb.append("█");
        }
        for (int i = 0; i < barLength - filled; i++) {
            sb.append("░");
        }
        return sb.toString();
    }

    private void showServerConfig() {
        System.out.println("\n" + "-".repeat(60));
        System.out.println("SERVER CONFIGURATION");
        System.out.println("-".repeat(60));
        
        System.out.printf("%n%-15s %-12s %-15s %-15s%n",
                "Name", "Max Conn", "Base RT (ms)", "Weight");
        System.out.println("-".repeat(57));
        
        for (Server server : servers) {
            System.out.printf("%-15s %-12d %-15d %.2f%n",
                    server.getName(),
                    server.getMaxConcurrentConnections(),
                    server.getBaseResponseTimeMs(),
                    server.getPriorityWeight());
        }
    }

    private void showPerformanceMultipliers() {
        System.out.println("\n" + "-".repeat(60));
        System.out.println("PERFORMANCE MULTIPLIERS");
        System.out.println("-".repeat(60));
        System.out.println("\n(Multiplier < 1.0 = faster, Multiplier > 1.0 = slower)");
        
        System.out.printf("%n%-15s %-15s %-15s%n",
                "Server", "Request Type", "Multiplier");
        System.out.println("-".repeat(45));
        
        // Show all known multipliers
        for (Server server : servers) {
            for (RequestType type : RequestType.getAllTypes()) {
                double multiplier = performanceMultipliers.getMultiplier(
                        server.getName(), type.getName());
                if (multiplier != 1.0) {  // Only show non-default
                    System.out.printf("%-15s %-15s %.2f%n",
                            server.getName(), type.getName(), multiplier);
                }
            }
        }
        
        System.out.println("\n(Default multiplier is 1.0 for unconfigured pairs)");
    }

    private int getIntInput(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(scanner.nextLine().trim());
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.printf("Please enter a value between %d and %d.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    public static void main(String[] args) {
        try {
            Main app = new Main();
            app.run();
        } catch (IOException e) {
            System.err.println("Error loading configuration: " + e.getMessage());
            System.err.println("Make sure " + SERVERS_CSV + " and " + MULTIPLIERS_CSV + " exist.");
            System.exit(1);
        }
    }
}

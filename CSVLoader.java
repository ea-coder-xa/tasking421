package com.loadbalancer;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for loading configuration from CSV files.
 */
public class CSVLoader {

    /**
     * Loads servers from a CSV file.
     * Expected format: name,maxConcurrentConnections,baseResponseTimeMs,priorityWeight
     */
    public static List<Server> loadServers(String filePath) throws IOException {
        List<Server> servers = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean firstLine = true;
            
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                
                // Skip header line
                if (firstLine && line.toLowerCase().contains("name")) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;
                
                String[] parts = line.split(",");
                if (parts.length < 4) {
                    System.err.println("Skipping invalid server line: " + line);
                    continue;
                }
                
                try {
                    String name = parts[0].trim();
                    int maxConn = Integer.parseInt(parts[1].trim());
                    int baseResponseTime = Integer.parseInt(parts[2].trim());
                    double weight = Double.parseDouble(parts[3].trim());
                    
                    servers.add(new Server(name, maxConn, baseResponseTime, weight));
                } catch (NumberFormatException e) {
                    System.err.println("Skipping line with invalid numbers: " + line);
                }
            }
        }
        
        return servers;
    }

    /**
     * Loads performance multipliers from a CSV file.
     * Expected format: serverName,requestType,multiplier
     */
    public static PerformanceMultiplier loadPerformanceMultipliers(String filePath) throws IOException {
        PerformanceMultiplier pm = new PerformanceMultiplier();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean firstLine = true;
            
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                
                // Skip header line
                if (firstLine && line.toLowerCase().contains("server")) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;
                
                String[] parts = line.split(",");
                if (parts.length < 3) {
                    System.err.println("Skipping invalid multiplier line: " + line);
                    continue;
                }
                
                try {
                    String serverName = parts[0].trim();
                    String requestType = parts[1].trim();
                    double multiplier = Double.parseDouble(parts[2].trim());
                    
                    pm.addMultiplier(serverName, requestType, multiplier);
                } catch (NumberFormatException e) {
                    System.err.println("Skipping line with invalid multiplier: " + line);
                }
            }
        }
        
        return pm;
    }
}

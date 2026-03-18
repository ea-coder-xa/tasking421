package com.loadbalancer;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Defines available request types for simulation.
 */
public enum RequestType {
    READ("READ"),
    WRITE("WRITE"),
    COMPUTE("COMPUTE"),
    SEARCH("SEARCH"),
    UPLOAD("UPLOAD"),
    DOWNLOAD("DOWNLOAD");

    private final String name;

    RequestType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public static RequestType fromString(String str) {
        for (RequestType type : values()) {
            if (type.name.equalsIgnoreCase(str.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown request type: " + str);
    }

    public static List<RequestType> getAllTypes() {
        return Arrays.asList(values());
    }

    public static RequestType getRandom(Random random) {
        RequestType[] types = values();
        return types[random.nextInt(types.length)];
    }

    @Override
    public String toString() {
        return name;
    }
}

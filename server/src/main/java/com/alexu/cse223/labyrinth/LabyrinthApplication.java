package com.alexu.cse223.labyrinth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application entry point for The Labyrinth of Alexandria server.
 */
@SpringBootApplication
public class LabyrinthApplication {

    /**
     * Launches the embedded Spring Boot REST server.
     *
     * @param args standard command-line arguments passed to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(LabyrinthApplication.class, args);
    }
}

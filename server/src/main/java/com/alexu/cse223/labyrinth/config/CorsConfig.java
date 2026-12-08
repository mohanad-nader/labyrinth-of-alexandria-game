package com.alexu.cse223.labyrinth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Allows the Angular development server on port 4200 to invoke {@code /api/**} endpoints.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /**
     * Registers the cross-origin rule for the REST API.
     *
     * @param registry Spring MVC CORS registry to configure
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins("http://localhost:4200")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*");
    }
}

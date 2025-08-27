package com.example.servicedemo.config;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.config.MeterFilter;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for metrics collection and customization.
 * 
 * <p>This configuration class customizes the Micrometer metrics registry to:
 * <ul>
 *   <li>Add common tags to all metrics for better organization</li>
 *   <li>Filter out actuator endpoint metrics to reduce noise</li>
 *   <li>Set application-specific metadata</li>
 * </ul></p>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class MetricsConfig {

    /**
     * Customizes the meter registry with common tags and filters.
     * 
     * <p>This customizer:</p>
     * <ul>
     *   <li>Filters out actuator endpoint metrics to reduce clutter</li>
     *   <li>Adds common tags to identify the service and version</li>
     * </ul>
     * 
     * @return a meter registry customizer
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags() {
        return registry -> registry.config()
                .meterFilter(MeterFilter.deny(id -> {
                    var uri = id.getTag("uri");
                    // Filter out actuator endpoints to reduce metric noise
                    return uri != null && uri.startsWith("/actuator");
                }))
                .commonTags(
                    "service", "service-demo",
                    "version", "0.0.1-SNAPSHOT",
                    "environment", System.getProperty("spring.profiles.active", "default")
                );
    }
}
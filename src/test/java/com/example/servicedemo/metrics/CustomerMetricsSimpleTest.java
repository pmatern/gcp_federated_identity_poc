package com.example.servicedemo.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerMetricsSimpleTest {

    private CustomerMetrics customerMetrics;
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        customerMetrics = new CustomerMetrics(meterRegistry);
    }

    @Test
    void shouldIncrementCreatedCounter() {
        double beforeCount = meterRegistry.counter("customers.created").count();
        
        customerMetrics.incrementCreated();
        
        double afterCount = meterRegistry.counter("customers.created").count();
        assertThat(afterCount).isEqualTo(beforeCount + 1);
    }

    @Test
    void shouldIncrementUpdatedCounter() {
        double beforeCount = meterRegistry.counter("customers.updated").count();
        
        customerMetrics.incrementUpdated();
        
        double afterCount = meterRegistry.counter("customers.updated").count();
        assertThat(afterCount).isEqualTo(beforeCount + 1);
    }

    @Test
    void shouldIncrementDeletedCounter() {
        double beforeCount = meterRegistry.counter("customers.deleted").count();
        
        customerMetrics.incrementDeleted();
        
        double afterCount = meterRegistry.counter("customers.deleted").count();
        assertThat(afterCount).isEqualTo(beforeCount + 1);
    }

    @Test
    void shouldStartAndStopCreateTimer() {
        Timer.Sample sample = customerMetrics.startCreateTimer();
        
        assertThat(sample).isNotNull();
        
        customerMetrics.stopCreateTimer(sample);
        
        Timer timer = meterRegistry.timer("customer.service.create");
        assertThat(timer.count()).isEqualTo(1);
    }

    @Test
    void shouldStartAndStopControllerCreateTimer() {
        Timer.Sample sample = customerMetrics.startControllerCreateTimer();
        
        assertThat(sample).isNotNull();
        
        customerMetrics.stopControllerCreateTimer(sample);
        
        Timer timer = meterRegistry.timer("customer.controller.create");
        assertThat(timer.count()).isEqualTo(1);
    }
}
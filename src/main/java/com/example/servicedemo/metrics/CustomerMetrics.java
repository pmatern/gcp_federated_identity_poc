package com.example.servicedemo.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Metrics collection component for customer operations.
 * 
 * <p>This class provides comprehensive metrics collection for both service-layer
 * and controller-layer operations. It uses Micrometer to track counters for business
 * events and timers for operation durations.</p>
 * 
 * <p>Metrics collected include:</p>
 * <ul>
 *   <li>Counters for create, update, and delete operations</li>
 *   <li>Timers for all service method execution times</li>
 *   <li>Timers for all REST controller method execution times</li>
 * </ul>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Component
public class CustomerMetrics {

    /**
     * Enumeration of all operation types for which metrics are collected.
     */
    public enum OperationType {
        SERVICE_CREATE("customer.service.create", "Time taken to create customer"),
        SERVICE_FIND_BY_ID("customer.service.findById", "Time taken to find customer by ID"),
        SERVICE_FIND_ALL("customer.service.findAll", "Time taken to find all customers"),
        SERVICE_UPDATE("customer.service.update", "Time taken to update customer"),
        SERVICE_DELETE("customer.service.delete", "Time taken to delete customer"),
        SERVICE_FIND_BY_EMAIL("customer.service.findByEmail", "Time taken to find customer by email"),
        SERVICE_COUNT("customer.service.count", "Time taken to count customers"),
        CONTROLLER_CREATE("customer.controller.create", "Time taken to create customer via REST"),
        CONTROLLER_GET_BY_ID("customer.controller.getById", "Time taken to get customer by ID via REST"),
        CONTROLLER_GET_ALL("customer.controller.getAll", "Time taken to get all customers via REST"),
        CONTROLLER_UPDATE("customer.controller.update", "Time taken to update customer via REST"),
        CONTROLLER_DELETE("customer.controller.delete", "Time taken to delete customer via REST"),
        CONTROLLER_SEARCH("customer.controller.search", "Time taken to search customers via REST"),
        CONTROLLER_COUNT("customer.controller.count", "Time taken to count customers via REST");

        private final String metricName;
        private final String description;

        OperationType(String metricName, String description) {
            this.metricName = metricName;
            this.description = description;
        }

        public String getMetricName() {
            return metricName;
        }

        public String getDescription() {
            return description;
        }
    }

    private final Counter customerCreatedCounter;
    private final Counter customerUpdatedCounter;
    private final Counter customerDeletedCounter;
    private final Map<OperationType, Timer> timers;

    private Optional<Timer> getTimer(OperationType operationType) {
        return Optional.ofNullable(timers.get(operationType));
    }

    /**
     * Constructs a new CustomerMetrics instance and registers all metrics.
     * 
     * @param meterRegistry the Micrometer meter registry to use for metric registration
     */
    public CustomerMetrics(MeterRegistry meterRegistry) {
        this.customerCreatedCounter = Counter.builder("customers.created")
                .description("Number of customers created")
                .register(meterRegistry);
        this.customerUpdatedCounter = Counter.builder("customers.updated")
                .description("Number of customers updated")
                .register(meterRegistry);
        this.customerDeletedCounter = Counter.builder("customers.deleted")
                .description("Number of customers deleted")
                .register(meterRegistry);
        
        this.timers = Arrays.stream(OperationType.values())
                .collect(() -> new EnumMap<>(OperationType.class),
                        (map, operationType) -> map.put(operationType, 
                                Timer.builder(operationType.getMetricName())
                                     .description(operationType.getDescription())
                                     .register(meterRegistry)),
                        EnumMap::putAll);
    }

    /**
     * Increments the customer created counter.
     */
    public void incrementCreated() {
        customerCreatedCounter.increment();
    }

    /**
     * Increments the customer updated counter.
     */
    public void incrementUpdated() {
        customerUpdatedCounter.increment();
    }

    /**
     * Increments the customer deleted counter.
     */
    public void incrementDeleted() {
        customerDeletedCounter.increment();
    }

    /**
     * Starts a timer for the specified operation type.
     * 
     * @param operationType the type of operation being timed
     * @return a Timer.Sample that can be used to stop the timer
     */
    public Timer.Sample startTimer(OperationType operationType) {
        return Timer.start();
    }

    /**
     * Stops the timer for the specified operation type.
     * 
     * @param operationType the type of operation being timed
     * @param sample the timer sample returned from startTimer
     */
    public void stopTimer(OperationType operationType, Timer.Sample sample) {
        getTimer(operationType)
                .ifPresent(sample::stop);
    }

    /**
     * Executes a supplier function while timing its execution.
     * 
     * @param operationType the type of operation being timed
     * @param supplier the function to execute and time
     * @param <T> the return type of the supplier
     * @return the result of the supplier execution
     */
    public <T> T timeExecution(OperationType operationType, Supplier<T> supplier) {
        return getTimer(operationType)
                .map(timer -> {
                    try {
                        return timer.recordCallable(supplier::get);
                    } catch (Exception e) {
                        throw new RuntimeException("Timer execution failed", e);
                    }
                })
                .orElseGet(supplier);
    }

    /**
     * Executes a runnable while timing its execution.
     * 
     * @param operationType the type of operation being timed
     * @param runnable the function to execute and time
     */
    public void timeExecution(OperationType operationType, Runnable runnable) {
        getTimer(operationType)
                .ifPresentOrElse(
                    timer -> {
                        try {
                            timer.recordCallable(() -> {
                                runnable.run();
                                return null;
                            });
                        } catch (Exception e) {
                            throw new RuntimeException("Timer execution failed", e);
                        }
                    },
                    runnable
                );
    }

    // Legacy methods for backward compatibility - consider deprecated

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_CREATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startCreateTimer() {
        return startTimer(OperationType.SERVICE_CREATE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_CREATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopCreateTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_CREATE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_FIND_BY_ID}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startFindByIdTimer() {
        return startTimer(OperationType.SERVICE_FIND_BY_ID);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_FIND_BY_ID}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopFindByIdTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_FIND_BY_ID, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_FIND_ALL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startFindAllTimer() {
        return startTimer(OperationType.SERVICE_FIND_ALL);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_FIND_ALL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopFindAllTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_FIND_ALL, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_UPDATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startUpdateTimer() {
        return startTimer(OperationType.SERVICE_UPDATE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_UPDATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopUpdateTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_UPDATE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_DELETE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startDeleteTimer() {
        return startTimer(OperationType.SERVICE_DELETE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_DELETE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopDeleteTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_DELETE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_FIND_BY_EMAIL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startFindByEmailTimer() {
        return startTimer(OperationType.SERVICE_FIND_BY_EMAIL);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_FIND_BY_EMAIL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopFindByEmailTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_FIND_BY_EMAIL, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#SERVICE_COUNT}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startCountTimer() {
        return startTimer(OperationType.SERVICE_COUNT);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#SERVICE_COUNT}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopCountTimer(Timer.Sample sample) {
        stopTimer(OperationType.SERVICE_COUNT, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_CREATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerCreateTimer() {
        return startTimer(OperationType.CONTROLLER_CREATE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_CREATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerCreateTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_CREATE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_GET_BY_ID}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerGetByIdTimer() {
        return startTimer(OperationType.CONTROLLER_GET_BY_ID);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_GET_BY_ID}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerGetByIdTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_GET_BY_ID, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_GET_ALL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerGetAllTimer() {
        return startTimer(OperationType.CONTROLLER_GET_ALL);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_GET_ALL}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerGetAllTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_GET_ALL, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_UPDATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerUpdateTimer() {
        return startTimer(OperationType.CONTROLLER_UPDATE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_UPDATE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerUpdateTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_UPDATE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_DELETE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerDeleteTimer() {
        return startTimer(OperationType.CONTROLLER_DELETE);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_DELETE}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerDeleteTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_DELETE, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_SEARCH}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerSearchTimer() {
        return startTimer(OperationType.CONTROLLER_SEARCH);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_SEARCH}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerSearchTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_SEARCH, sample);
    }

    /**
     * @deprecated Use {@link #startTimer(OperationType)} with {@link OperationType#CONTROLLER_COUNT}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public Timer.Sample startControllerCountTimer() {
        return startTimer(OperationType.CONTROLLER_COUNT);
    }

    /**
     * @deprecated Use {@link #stopTimer(OperationType, Timer.Sample)} with {@link OperationType#CONTROLLER_COUNT}
     */
    @Deprecated(since = "1.0", forRemoval = true)
    public void stopControllerCountTimer(Timer.Sample sample) {
        stopTimer(OperationType.CONTROLLER_COUNT, sample);
    }
}
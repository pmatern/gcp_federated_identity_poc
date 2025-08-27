package com.example.servicedemo.config;

import org.springframework.boot.web.embedded.tomcat.TomcatProtocolHandlerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;

import java.util.concurrent.Executors;

/**
 * Configuration for Tomcat server customization with virtual threads.
 * 
 * <p>This configuration enables Java virtual threads (Project Loom) for improved
 * performance and resource utilization in I/O-heavy workloads. Virtual threads
 * are lightweight threads that can handle thousands of concurrent connections
 * with minimal resource overhead.</p>
 * 
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Configuration
public class TomcatConfig {

    /**
     * Customizes the Tomcat protocol handler to use virtual threads.
     * 
     * <p>This customizer replaces the default thread pool with a virtual thread
     * executor, allowing the server to handle many more concurrent connections
     * with lower resource usage.</p>
     * 
     * @return a protocol handler customizer that enables virtual threads
     */
    @Bean
    public TomcatProtocolHandlerCustomizer<?> protocolHandlerVirtualThreadExecutorCustomizer() {
        return protocolHandler -> protocolHandler.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }

    /**
     * Provides an async task executor using virtual threads.
     * 
     * <p>This executor can be used for asynchronous operations throughout
     * the application, leveraging virtual threads for better scalability.</p>
     * 
     * @return an async task executor using virtual threads
     */
    @Bean
    public AsyncTaskExecutor applicationTaskExecutor() {
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }
}
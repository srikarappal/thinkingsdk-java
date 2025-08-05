package com.thinkingsdk.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ThinkingSDK Java Client
 * 
 * Enterprise-grade runtime debugging and AI-powered insights for Java applications.
 * 
 * Usage:
 *   ThinkingSDK.start("user-service", "sk_live_XXXX", "http://localhost:8000");
 *   
 * With custom trace ID:
 *   ThinkingSDK.start("user-service", "sk_live_XXXX", "http://localhost:8000", "req_abc123");
 */
public class ThinkingSDK {
    
    private static final Logger logger = Logger.getLogger(ThinkingSDK.class.getName());
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final AtomicBoolean initialized = new AtomicBoolean(false);
    private static final AtomicBoolean active = new AtomicBoolean(false);
    
    // Configuration
    private static String serviceName;
    private static String apiKey;
    private static String serverUrl;
    private static String traceId;
    private static ThinkingSDKConfig config;
    
    // Runtime components
    private static HttpClient httpClient;
    private static ScheduledExecutorService executor;
    private static BlockingQueue<ObjectNode> eventQueue;
    private static Thread eventSender;
    private static ThreadMXBean threadMXBean;
    
    // Statistics
    private static final AtomicLong totalEvents = new AtomicLong(0);
    private static final AtomicLong sentEvents = new AtomicLong(0);
    private static final AtomicLong failedEvents = new AtomicLong(0);
    
    /**
     * Start ThinkingSDK with automatic trace ID generation
     */
    public static void start(String serviceName, String apiKey, String serverUrl) {
        start(serviceName, apiKey, serverUrl, generateTraceId(), new ThinkingSDKConfig());
    }
    
    /**
     * Start ThinkingSDK with custom trace ID
     */
    public static void start(String serviceName, String apiKey, String serverUrl, String traceId) {
        start(serviceName, apiKey, serverUrl, traceId, new ThinkingSDKConfig());
    }
    
    /**
     * Start ThinkingSDK with full configuration
     */
    public static void start(String serviceName, String apiKey, String serverUrl, String traceId, ThinkingSDKConfig config) {
        if (!initialized.compareAndSet(false, true)) {
            logger.warning("ThinkingSDK already initialized");
            return;
        }
        
        try {
            // Store configuration
            ThinkingSDK.serviceName = serviceName;
            ThinkingSDK.apiKey = apiKey;
            ThinkingSDK.serverUrl = serverUrl.endsWith("/") ? serverUrl : serverUrl + "/";
            ThinkingSDK.traceId = traceId;
            ThinkingSDK.config = config;
            
            // Initialize components
            initializeComponents();
            
            // Set up runtime hooks
            setupRuntimeHooks();
            
            active.set(true);
            
            logger.info("ThinkingSDK started for service: " + serviceName + ", trace: " + traceId);
            
            // Send initialization event
            captureEvent("sdk_initialized", Map.of(
                "service_name", serviceName,
                "trace_id", traceId,
                "java_version", System.getProperty("java.version"),
                "config", config.toMap()
            ), null);
            
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to start ThinkingSDK", e);
            stop();
        }
    }
    
    /**
     * Stop ThinkingSDK and cleanup resources
     */
    public static void stop() {
        if (!active.compareAndSet(true, false)) {
            return;
        }
        
        try {
            // Send final statistics
            captureEvent("sdk_stopping", Map.of(
                "total_events", totalEvents.get(),
                "sent_events", sentEvents.get(),
                "failed_events", failedEvents.get()
            ), null);
            
            // Shutdown components
            if (executor != null && !executor.isShutdown()) {
                executor.shutdown();
                executor.awaitTermination(5, TimeUnit.SECONDS);
            }
            
            if (eventSender != null && eventSender.isAlive()) {
                eventSender.interrupt();
                eventSender.join(5000);
            }
            
            logger.info("ThinkingSDK stopped");
            
        } catch (Exception e) {
            logger.log(Level.WARNING, "Error during ThinkingSDK shutdown", e);
        } finally {
            initialized.set(false);
        }
    }
    
    /**
     * Capture a custom event with context
     */
    public static void captureEvent(String eventType, Map<String, Object> data, Throwable exception) {
        if (!active.get()) {
            return;
        }
        
        try {
            ObjectNode event = objectMapper.createObjectNode();
            event.put("ts", Instant.now().toEpochMilli() / 1000.0);
            event.put("pid", ProcessHandle.current().pid());
            event.put("thread", Thread.currentThread().getName());
            event.put("service", serviceName);
            event.put("trace_id", traceId);
            event.put("event", eventType);
            
            // Add runtime context
            Runtime runtime = Runtime.getRuntime();
            ObjectNode runtimeInfo = objectMapper.createObjectNode();
            runtimeInfo.put("memory_used", runtime.totalMemory() - runtime.freeMemory());
            runtimeInfo.put("memory_total", runtime.totalMemory());
            runtimeInfo.put("cpu_time", threadMXBean.getCurrentThreadCpuTime());
            event.set("runtime", runtimeInfo);
            
            // Add custom data
            if (data != null && !data.isEmpty()) {
                ObjectNode dataNode = objectMapper.valueToTree(data);
                event.set("data", dataNode);
            }
            
            // Add exception information
            if (exception != null) {
                ObjectNode exceptionNode = objectMapper.createObjectNode();
                exceptionNode.put("type", exception.getClass().getSimpleName());
                exceptionNode.put("message", exception.getMessage());
                
                // Stack trace (limited to prevent huge payloads)
                List<String> stackTrace = new ArrayList<>();
                for (StackTraceElement element : Arrays.copyOf(exception.getStackTrace(), 
                    Math.min(exception.getStackTrace().length, config.getMaxStackFrames()))) {
                    stackTrace.add(element.toString());
                }
                exceptionNode.set("stack_trace", objectMapper.valueToTree(stackTrace));
                
                event.set("exception", exceptionNode);
            }
            
            // Queue event for sending
            if (!eventQueue.offer(event)) {
                failedEvents.incrementAndGet();
                logger.warning("Event queue full, dropping event");
            } else {
                totalEvents.incrementAndGet();
            }
            
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to capture event", e);
            failedEvents.incrementAndGet();
        }
    }
    
    /**
     * Get current SDK statistics
     */
    public static Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("active", active.get());
        stats.put("service_name", serviceName);
        stats.put("trace_id", traceId);
        stats.put("total_events", totalEvents.get());
        stats.put("sent_events", sentEvents.get());
        stats.put("failed_events", failedEvents.get());
        stats.put("queue_size", eventQueue != null ? eventQueue.size() : 0);
        return stats;
    }
    
    private static void initializeComponents() {
        // HTTP client for sending events
        httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(config.getHttpTimeoutSeconds()))
            .build();
        
        // Event queue
        eventQueue = new ArrayBlockingQueue<>(config.getQueueSize());
        
        // Executor for background tasks
        executor = Executors.newScheduledThreadPool(2);
        
        // Thread monitoring
        threadMXBean = ManagementFactory.getThreadMXBean();
        if (threadMXBean.isThreadCpuTimeSupported()) {
            threadMXBean.setThreadCpuTimeEnabled(true);
        }
        
        // Start event sender thread
        startEventSender();
    }
    
    private static void setupRuntimeHooks() {
        // Add shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("JVM shutting down, stopping ThinkingSDK");
            stop();
        }));
        
        // Set up uncaught exception handler
        Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
            captureEvent("uncaught_exception", Map.of(
                "thread_name", thread.getName(),
                "thread_id", thread.getId()
            ), exception);
            
            // Call original handler if it exists
            Thread.UncaughtExceptionHandler originalHandler = Thread.getDefaultUncaughtExceptionHandler();
            if (originalHandler != null) {
                originalHandler.uncaughtException(thread, exception);
            }
        });
        
        // Schedule periodic health checks
        executor.scheduleAtFixedRate(() -> {
            try {
                captureEvent("health_check", Map.of(
                    "uptime_ms", ManagementFactory.getRuntimeMXBean().getUptime(),
                    "total_events", totalEvents.get(),
                    "queue_size", eventQueue.size()
                ), null);
            } catch (Exception e) {
                logger.log(Level.WARNING, "Health check failed", e);
            }
        }, config.getHealthCheckIntervalSeconds(), config.getHealthCheckIntervalSeconds(), TimeUnit.SECONDS);
    }
    
    private static void startEventSender() {
        eventSender = new Thread(() -> {
            List<ObjectNode> batch = new ArrayList<>();
            
            while (active.get() || !eventQueue.isEmpty()) {
                try {
                    // Collect batch of events
                    batch.clear();
                    ObjectNode event = eventQueue.poll(1, TimeUnit.SECONDS);
                    
                    if (event != null) {
                        batch.add(event);
                        
                        // Collect more events for batching (up to batch size)
                        eventQueue.drainTo(batch, config.getBatchSize() - 1);
                        
                        // Send batch
                        sendEventBatch(batch);
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    logger.log(Level.WARNING, "Error in event sender", e);
                    try {
                        Thread.sleep(1000); // Back off on error
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }, "ThinkingSDK-EventSender");
        
        eventSender.setDaemon(true);
        eventSender.start();
    }
    
    private static void sendEventBatch(List<ObjectNode> events) {
        if (events.isEmpty()) {
            return;
        }
        
        try {
            // Send events individually for now (can be optimized to batch endpoint later)
            for (ObjectNode event : events) {
                sendSingleEvent(event);
            }
            
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send event batch", e);
            failedEvents.addAndGet(events.size());
        }
    }
    
    private static void sendSingleEvent(ObjectNode event) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(serverUrl + "ingest"))
                .header("Content-Type", "application/json")
                .header("X-THINKINGSDK-KEY", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(event)))
                .timeout(Duration.ofSeconds(config.getHttpTimeoutSeconds()))
                .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                sentEvents.incrementAndGet();
            } else {
                failedEvents.incrementAndGet();
                logger.warning("Failed to send event: HTTP " + response.statusCode() + " - " + response.body());
            }
            
        } catch (Exception e) {
            failedEvents.incrementAndGet();
            logger.log(Level.WARNING, "Exception sending event", e);
        }
    }
    
    private static String generateTraceId() {
        return "req_" + UUID.randomUUID().toString().substring(0, 8) + "_" + 
               (System.currentTimeMillis() / 1000);
    }
    
    /**
     * Manual method instrumentation for critical business logic
     */
    public static void instrumentMethod(String methodName, Runnable method) {
        instrumentMethod(methodName, () -> {
            method.run();
            return null;
        });
    }
    
    public static <T> T instrumentMethod(String methodName, Callable<T> method) {
        long startTime = System.nanoTime();
        Map<String, Object> context = new HashMap<>();
        context.put("method_name", methodName);
        context.put("start_time", startTime);
        
        try {
            T result = method.call();
            
            long duration = System.nanoTime() - startTime;
            context.put("duration_ns", duration);
            context.put("success", true);
            
            captureEvent("method_call", context, null);
            
            return result;
            
        } catch (Exception e) {
            long duration = System.nanoTime() - startTime;
            context.put("duration_ns", duration);
            context.put("success", false);
            
            captureEvent("method_exception", context, e);
            
            if (e instanceof RuntimeException) {
                throw (RuntimeException) e;
            } else {
                throw new RuntimeException(e);
            }
        }
    }
}
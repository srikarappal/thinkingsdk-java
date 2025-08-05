package com.thinkingsdk.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration class for ThinkingSDK Java client
 */
public class ThinkingSDKConfig {
    
    // Default configuration values
    private static final int DEFAULT_QUEUE_SIZE = 10000;
    private static final int DEFAULT_BATCH_SIZE = 50;
    private static final int DEFAULT_HTTP_TIMEOUT_SECONDS = 10;
    private static final int DEFAULT_HEALTH_CHECK_INTERVAL_SECONDS = 30;
    private static final int DEFAULT_MAX_STACK_FRAMES = 10;
    private static final double DEFAULT_SAMPLING_RATE = 1.0;
    
    // Configuration properties
    private int queueSize = DEFAULT_QUEUE_SIZE;
    private int batchSize = DEFAULT_BATCH_SIZE;
    private int httpTimeoutSeconds = DEFAULT_HTTP_TIMEOUT_SECONDS;
    private int healthCheckIntervalSeconds = DEFAULT_HEALTH_CHECK_INTERVAL_SECONDS;
    private int maxStackFrames = DEFAULT_MAX_STACK_FRAMES;
    private double samplingRate = DEFAULT_SAMPLING_RATE;
    private boolean enableAutoInstrumentation = false;
    private boolean enableMethodTiming = true;
    private boolean enableExceptionCapture = true;
    private boolean enableHealthChecks = true;
    
    public ThinkingSDKConfig() {
        // Default constructor with default values
    }
    
    // Builder pattern for easy configuration
    public static class Builder {
        private ThinkingSDKConfig config = new ThinkingSDKConfig();
        
        public Builder queueSize(int queueSize) {
            config.queueSize = queueSize;
            return this;
        }
        
        public Builder batchSize(int batchSize) {
            config.batchSize = batchSize;
            return this;
        }
        
        public Builder httpTimeout(int seconds) {
            config.httpTimeoutSeconds = seconds;
            return this;
        }
        
        public Builder healthCheckInterval(int seconds) {
            config.healthCheckIntervalSeconds = seconds;
            return this;
        }
        
        public Builder maxStackFrames(int frames) {
            config.maxStackFrames = frames;
            return this;
        }
        
        public Builder samplingRate(double rate) {
            if (rate < 0.0 || rate > 1.0) {
                throw new IllegalArgumentException("Sampling rate must be between 0.0 and 1.0");
            }
            config.samplingRate = rate;
            return this;
        }
        
        public Builder enableAutoInstrumentation(boolean enable) {
            config.enableAutoInstrumentation = enable;
            return this;
        }
        
        public Builder enableMethodTiming(boolean enable) {
            config.enableMethodTiming = enable;
            return this;
        }
        
        public Builder enableExceptionCapture(boolean enable) {
            config.enableExceptionCapture = enable;
            return this;
        }
        
        public Builder enableHealthChecks(boolean enable) {
            config.enableHealthChecks = enable;
            return this;
        }
        
        public ThinkingSDKConfig build() {
            return config;
        }
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    // Getters
    public int getQueueSize() { return queueSize; }
    public int getBatchSize() { return batchSize; }
    public int getHttpTimeoutSeconds() { return httpTimeoutSeconds; }
    public int getHealthCheckIntervalSeconds() { return healthCheckIntervalSeconds; }
    public int getMaxStackFrames() { return maxStackFrames; }
    public double getSamplingRate() { return samplingRate; }
    public boolean isAutoInstrumentationEnabled() { return enableAutoInstrumentation; }
    public boolean isMethodTimingEnabled() { return enableMethodTiming; }
    public boolean isExceptionCaptureEnabled() { return enableExceptionCapture; }
    public boolean isHealthChecksEnabled() { return enableHealthChecks; }
    
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("queue_size", queueSize);
        map.put("batch_size", batchSize);
        map.put("http_timeout_seconds", httpTimeoutSeconds);
        map.put("health_check_interval_seconds", healthCheckIntervalSeconds);
        map.put("max_stack_frames", maxStackFrames);
        map.put("sampling_rate", samplingRate);
        map.put("auto_instrumentation_enabled", enableAutoInstrumentation);
        map.put("method_timing_enabled", enableMethodTiming);
        map.put("exception_capture_enabled", enableExceptionCapture);
        map.put("health_checks_enabled", enableHealthChecks);
        return map;
    }
}
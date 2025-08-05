package examples;

import com.thinkingsdk.client.ThinkingSDK;
import com.thinkingsdk.client.ThinkingSDKConfig;

import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Basic usage examples for ThinkingSDK Java client
 */
public class BasicUsage {
    
    public static void main(String[] args) {
        // Example 1: Simple setup
        basicSetup();
        
        // Example 2: Configuration with custom settings
        configuredSetup();
        
        // Example 3: Method instrumentation
        methodInstrumentation();
        
        // Example 4: Exception handling
        exceptionHandling();
        
        // Cleanup
        ThinkingSDK.stop();
    }
    
    /**
     * Example 1: Basic setup with automatic trace ID
     */
    public static void basicSetup() {
        System.out.println("=== Basic Setup ===");
        
        // Start ThinkingSDK - this is all you need!
        ThinkingSDK.start(
            "payment-service",           // Service name
            "sk_live_XXXX",             // API key
            "http://localhost:8000"      // Server URL
        );
        
        // Your business logic continues normally
        processPayment(100.0, "USD");
        
        // SDK automatically captures events and sends them to the server
        System.out.println("Stats: " + ThinkingSDK.getStats());
    }
    
    /**
     * Example 2: Configuration with custom settings
     */
    public static void configuredSetup() {
        System.out.println("\n=== Configured Setup ===");
        
        // Create custom configuration
        ThinkingSDKConfig config = ThinkingSDKConfig.builder()
            .samplingRate(0.5)              // Sample 50% of events
            .batchSize(25)                  // Smaller batches
            .enableMethodTiming(true)       // Enable method timing
            .enableExceptionCapture(true)   // Enable exception capture
            .build();
        
        // Start with custom trace ID and configuration
        ThinkingSDK.start(
            "user-service",
            "sk_live_XXXX", 
            "http://localhost:8000",
            "req_custom_123",               // Custom trace ID
            config                          // Custom configuration
        );
        
        // Your code runs normally
        authenticateUser("john@example.com");
    }
    
    /**
     * Example 3: Manual method instrumentation
     */
    public static void methodInstrumentation() {
        System.out.println("\n=== Method Instrumentation ===");
        
        // Instrument a method call
        String result = ThinkingSDK.instrumentMethod("database_query", () -> {
            // Simulate database query
            try {
                Thread.sleep(100); // Simulate DB latency
                return "SELECT * FROM users WHERE id = 123";
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
        
        System.out.println("Query result: " + result);
        
        // Instrument method with return value
        Double calculation = ThinkingSDK.instrumentMethod("calculate_tax", () -> {
            return calculateTax(100.0, 0.08);
        });
        
        System.out.println("Tax calculation: " + calculation);
    }
    
    /**
     * Example 4: Exception handling and custom events
     */
    public static void exceptionHandling() {
        System.out.println("\n=== Exception Handling ===");
        
        try {
            // This will throw an exception
            riskyOperation();
            
        } catch (Exception e) {
            // Capture custom event with exception context
            ThinkingSDK.captureEvent("business_logic_error", Map.of(
                "operation", "risky_operation",
                "user_id", "123",
                "severity", "high"
            ), e);
            
            System.out.println("Exception captured and sent to ThinkingSDK");
        }
        
        // Capture custom business events
        ThinkingSDK.captureEvent("order_completed", Map.of(
            "order_id", "ORD-789",
            "amount", 150.0,
            "currency", "USD",
            "customer_id", "CUST-456"
        ));
    }
    
    // Helper methods for examples
    
    private static void processPayment(double amount, String currency) {
        System.out.println("Processing payment: " + amount + " " + currency);
        
        // Simulate payment processing
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // Capture business event
        ThinkingSDK.captureEvent("payment_processed", Map.of(
            "amount", amount,
            "currency", currency,
            "status", "success"
        ));
    }
    
    private static void authenticateUser(String email) {
        System.out.println("Authenticating user: " + email);
        
        // Simulate authentication
        boolean isValid = email.contains("@");
        
        ThinkingSDK.captureEvent("user_authentication", Map.of(
            "email", email,
            "success", isValid
        ));
    }
    
    private static double calculateTax(double amount, double rate) {
        return amount * rate;
    }
    
    private static void riskyOperation() {
        // Simulate a business logic error
        throw new IllegalStateException("Invalid business state: account balance insufficient");
    }
}
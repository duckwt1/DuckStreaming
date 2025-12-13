package com.duckwt.client.config;

/**
 * Application Configuration
 * 
 * LAN Setup:
 * 1. Tìm IP của máy chạy Backend: ipconfig → IPv4 Address
 * 2. Thay SERVER_IP bên dưới (ví dụ: "192.168.1.100")
 * 3. Compile lại: mvnw clean compile
 * 
 * Local Setup (1 máy):
 * - Để SERVER_IP = "localhost"
 */
public class AppConfig {
    
    // ========================================
    // THAY IP NÀY CHO ĐÚNG VỚI MÁY BACKEND
    // ========================================
    private static final String SERVER_IP = "192.168.56.1"; // ← Sửa thành IP thật nếu dùng LAN
    // Ví dụ: "192.168.1.100"
    
    private static final String SERVER_PORT = "8080";
    
    // HTTP API URLs
    public static final String API_BASE_URL = "http://" + SERVER_IP + ":" + SERVER_PORT + "/api";
    
    // WebSocket URLs
    public static final String WS_BASE_URL = "ws://" + SERVER_IP + ":" + SERVER_PORT;
    
    // Helper methods
    public static String getApiUrl(String endpoint) {
        return API_BASE_URL + endpoint;
    }
    
    public static String getWebSocketUrl(String path) {
        return WS_BASE_URL + path;
    }
    
    public static String getServerInfo() {
        return "Server: " + SERVER_IP + ":" + SERVER_PORT;
    }
    
    // Debug info
    public static void printConfig() {
        System.out.println("=================================");
        System.out.println("📡 DuckStream Configuration");
        System.out.println("=================================");
        System.out.println("API URL:  " + API_BASE_URL);
        System.out.println("WebSocket: " + WS_BASE_URL);
        System.out.println("=================================");
    }
}

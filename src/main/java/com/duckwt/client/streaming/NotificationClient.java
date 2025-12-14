package com.duckwt.client.streaming;

import com.duckwt.client.model.User;
import com.google.gson.Gson;
import javafx.application.Platform;

import jakarta.websocket.*;
import java.net.URI;
import java.util.Map;
import java.util.function.Consumer;

/**
 * WebSocket client for real-time notifications
 * Receives notifications when followed streamers go live
 */
public class NotificationClient {

    private Session session;
    private volatile boolean connected = false;
    private Consumer<NotificationMessage> onNotificationReceived;
    private final Gson gson = new Gson();
    private Long userId;

    /**
     * Connect to notification service
     */
    public void connect(Long userId, String serverUrl) {
        this.userId = userId;
        
        try {
            String wsUrl = serverUrl + "/notifications/" + userId;
            System.out.println("🔔 Connecting to notifications: " + wsUrl);

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();

            session = container.connectToServer(new Endpoint() {
                @Override
                public void onOpen(Session session, EndpointConfig config) {
                    connected = true;
                    System.out.println("✅ Connected to notifications");

                    // Handle text messages (notifications)
                    session.addMessageHandler(new MessageHandler.Whole<String>() {
                        @Override
                        public void onMessage(String message) {
                            handleNotification(message);
                        }
                    });
                }

                @Override
                public void onClose(Session session, CloseReason closeReason) {
                    connected = false;
                    System.out.println("🔕 Notifications disconnected: " + closeReason.getReasonPhrase());
                }

                @Override
                public void onError(Session session, Throwable throwable) {
                    System.err.println("⚠️ Notification error: " + throwable.getMessage());
                }
            }, new URI(wsUrl));

        } catch (Exception e) {
            System.err.println("Failed to connect to notifications: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleNotification(String message) {
        try {
            System.out.println("🔔 Notification received: " + message);
            
            @SuppressWarnings("unchecked")
            Map<String, Object> msgData = gson.fromJson(message, Map.class);
            
            String type = (String) msgData.get("type");
            
            // Skip connection messages
            if ("CONNECTED".equals(type)) {
                return;
            }
            
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) msgData.get("data");
            String timestamp = (String) msgData.get("timestamp");
            
            NotificationMessage notification = new NotificationMessage(type, data, timestamp);
            
            if (onNotificationReceived != null) {
                Platform.runLater(() -> onNotificationReceived.accept(notification));
            }
        } catch (Exception e) {
            System.err.println("Error parsing notification: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Set callback for received notifications
     */
    public void setOnNotificationReceived(Consumer<NotificationMessage> callback) {
        this.onNotificationReceived = callback;
    }

    /**
     * Disconnect from notifications
     */
    public void disconnect() {
        connected = false;

        if (session != null && session.isOpen()) {
            try {
                session.close();
            } catch (Exception e) {
                System.err.println("Error closing notifications: " + e.getMessage());
            }
        }
    }

    public boolean isConnected() {
        return connected;
    }
    
    /**
     * Notification message data class
     */
    public static class NotificationMessage {
        private final String type;
        private final Map<String, Object> data;
        private final String timestamp;
        
        public NotificationMessage(String type, Map<String, Object> data, String timestamp) {
            this.type = type;
            this.data = data;
            this.timestamp = timestamp;
        }
        
        public String getType() {
            return type;
        }
        
        public Map<String, Object> getData() {
            return data;
        }
        
        public String getTimestamp() {
            return timestamp;
        }
        
        public String getStreamerName() {
            return (String) data.get("streamerName");
        }
        
        public String getStreamTitle() {
            return (String) data.get("streamTitle");
        }
        
        public Long getStreamId() {
            Object id = data.get("streamId");
            if (id instanceof Double) {
                return ((Double) id).longValue();
            }
            return (Long) id;
        }
        
        public String getMessage() {
            return (String) data.get("message");
        }
    }
}

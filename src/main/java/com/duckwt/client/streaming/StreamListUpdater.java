package com.duckwt.client.streaming;

import com.duckwt.client.model.StreamInfo;
import com.google.gson.Gson;
import javafx.application.Platform;

import jakarta.websocket.*;
import java.net.URI;
import java.util.function.Consumer;

/**
 * WebSocket client for receiving real-time stream list updates
 * Simple push-based alternative to polling
 */
public class StreamListUpdater {

    private Session session;
    private volatile boolean connected = false;
    private Consumer<StreamInfo> onStreamLive;
    private Consumer<Long> onStreamEnded;
    private Runnable onRefresh;
    private final Gson gson = new Gson();

    /**
     * Connect to backend for real-time stream updates
     * @param serverUrl WebSocket URL (e.g., ws://localhost:8080)
     */
    public void connect(String serverUrl) {
        try {
            String wsUrl = serverUrl + "/stream-updates"; // New endpoint for list updates
            System.out.println("📡 Connecting to stream updates: " + wsUrl);

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();

            session = container.connectToServer(new Endpoint() {
                @Override
                public void onOpen(Session session, EndpointConfig config) {
                    connected = true;
                    System.out.println("✅ Connected to stream updates");

                    // Handle text messages (JSON updates)
                    session.addMessageHandler(new MessageHandler.Whole<String>() {
                        @Override
                        public void onMessage(String message) {
                            handleUpdate(message);
                        }
                    });
                }

                @Override
                public void onClose(Session session, CloseReason closeReason) {
                    connected = false;
                    System.out.println("❌ Stream updates disconnected: " + closeReason.getReasonPhrase());
                }

                @Override
                public void onError(Session session, Throwable throwable) {
                    System.err.println("⚠️ Stream updates error: " + throwable.getMessage());
                }
            }, new URI(wsUrl));

        } catch (Exception e) {
            System.err.println("Failed to connect to stream updates: " + e.getMessage());
        }
    }

    private void handleUpdate(String message) {
        System.out.println("📨 Stream update: " + message);

        // Parse message format: {"type": "STREAM_LIVE", "stream": {...}}
        try {
            // Simple JSON parsing - you can create proper DTOs if needed
            if (message.contains("\"STREAM_LIVE\"") || message.contains("\"STREAM_ENDED\"")) {
                // Trigger full refresh on any change
                if (onRefresh != null) {
                    Platform.runLater(onRefresh);
                }
            }
        } catch (Exception e) {
            System.err.println("Error parsing update: " + e.getMessage());
        }
    }

    /**
     * Set callback for when any stream update happens
     */
    public void setOnRefresh(Runnable callback) {
        this.onRefresh = callback;
    }

    /**
     * Disconnect from updates
     */
    public void disconnect() {
        connected = false;

        if (session != null && session.isOpen()) {
            try {
                session.close();
            } catch (Exception e) {
                System.err.println("Error closing session: " + e.getMessage());
            }
        }
    }

    public boolean isConnected() {
        return connected;
    }
}

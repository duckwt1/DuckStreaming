package com.duckwt.client.streaming;

import com.duckwt.client.model.ChatMessage;
import com.duckwt.client.service.ApiClient;
import com.google.gson.Gson;
import javafx.application.Platform;

import jakarta.websocket.*;
import java.net.URI;
import java.util.function.Consumer;

/**
 * WebSocket client for stream chat
 * Simple text-based chat for viewers
 */
public class ChatClient {

    private Session session;
    private volatile boolean connected = false;
    private Consumer<ChatMessage> onMessageReceived;
    private final Gson gson = new Gson();
    private final ApiClient apiClient = ApiClient.getInstance();
    private Long streamId;

    /**
     * Connect to stream chat
     */
    public void connect(Long streamId, String serverUrl) {
        this.streamId = streamId;
        
        try {
            String wsUrl = serverUrl + "/chat/" + streamId;
            System.out.println("💬 Connecting to chat: " + wsUrl);

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();

            session = container.connectToServer(new Endpoint() {
                @Override
                public void onOpen(Session session, EndpointConfig config) {
                    connected = true;
                    System.out.println("✅ Connected to chat");

                    // Handle text messages (chat messages)
                    session.addMessageHandler(new MessageHandler.Whole<String>() {
                        @Override
                        public void onMessage(String message) {
                            handleChatMessage(message);
                        }
                    });
                }

                @Override
                public void onClose(Session session, CloseReason closeReason) {
                    connected = false;
                    System.out.println("❌ Chat disconnected: " + closeReason.getReasonPhrase());
                }

                @Override
                public void onError(Session session, Throwable throwable) {
                    System.err.println("⚠️ Chat error: " + throwable.getMessage());
                }
            }, new URI(wsUrl));

        } catch (Exception e) {
            System.err.println("Failed to connect to chat: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleChatMessage(String message) {
        try {
            System.out.println("📥 Received chat: " + message);
            ChatMessage chatMsg = gson.fromJson(message, ChatMessage.class);
            
            if (onMessageReceived != null && chatMsg != null) {
                Platform.runLater(() -> onMessageReceived.accept(chatMsg));
            }
        } catch (Exception e) {
            System.err.println("Error parsing chat message: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Send chat message
     */
    public void sendMessage(String message) {
        if (session != null && session.isOpen()) {
            try {
                ChatMessage chatMsg = new ChatMessage();
                chatMsg.setStreamId(streamId);
                chatMsg.setMessage(message);
                chatMsg.setType("CHAT");
                
                // Set user info
                if (apiClient.getCurrentUser() != null) {
                    chatMsg.setUserId(apiClient.getCurrentUser().getId());
                    chatMsg.setUsername(apiClient.getCurrentUser().getUsername());
                    chatMsg.setDisplayName(apiClient.getCurrentUser().getDisplayName());
                } else {
                    chatMsg.setDisplayName("Anonymous");
                }
                
                String json = gson.toJson(chatMsg);
                System.out.println("📤 Sending chat: " + json);
                session.getBasicRemote().sendText(json);
                
            } catch (Exception e) {
                System.err.println("Failed to send chat message: " + e.getMessage());
            }
        }
    }

    /**
     * Set callback for received messages
     */
    public void setOnMessageReceived(Consumer<ChatMessage> callback) {
        this.onMessageReceived = callback;
    }

    /**
     * Disconnect from chat
     */
    public void disconnect() {
        connected = false;

        if (session != null && session.isOpen()) {
            try {
                session.close();
            } catch (Exception e) {
                System.err.println("Error closing chat: " + e.getMessage());
            }
        }
    }

    public boolean isConnected() {
        return connected;
    }
}

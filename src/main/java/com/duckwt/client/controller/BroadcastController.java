package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.config.AppConfig;
import com.duckwt.client.model.ChatMessage;
import com.duckwt.client.model.StreamInfo;
import com.duckwt.client.service.ApiClient;
import com.duckwt.client.streaming.ChatClient;
import com.duckwt.client.streaming.ScreenStreamer;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.io.IOException;

/**
 * Broadcast Controller - Streamer side
 * Màn hình điều khiển phát sóng
 */
public class BroadcastController {
    
    @FXML private Label streamTitleLabel;
    @FXML private Label categoryLabel;
    @FXML private Label viewerCountLabel;
    @FXML private StackPane previewPane;
    @FXML private Button startStreamButton;
    @FXML private Button stopStreamButton;
    @FXML private Button endStreamButton;
    @FXML private Button backButton;
    @FXML private Label statusLabel;
    @FXML private ComboBox<String> screenCombo;
    @FXML private ComboBox<String> qualityCombo;
    @FXML private VBox chatMessagesBox;
    @FXML private ScrollPane chatScrollPane;
    @FXML private TextField chatInput;
    
    private StreamInfo stream;
    private boolean isStreaming = false;
    private ScreenStreamer screenStreamer;
    private ChatClient chatClient;
    private final ApiClient apiClient = ApiClient.getInstance();
    
    @FXML
    private void initialize() {
        // Populate combo boxes
        if (screenCombo != null) {
            screenCombo.getItems().addAll("Màn hình chính", "Màn hình phụ", "Chọn cửa sổ");
            screenCombo.getSelectionModel().selectFirst();
        }
        if (qualityCombo != null) {
            qualityCombo.getItems().addAll("720p (HD)", "1080p (Full HD)", "480p (SD)");
            qualityCombo.getSelectionModel().selectFirst();
        }
    }
    
    public void setStream(StreamInfo stream) {
        this.stream = stream;
        updateUI();
    }
    
    private void updateUI() {
        if (stream != null) {
            streamTitleLabel.setText(stream.getTitle());
            categoryLabel.setText("Danh mục: " + stream.getCategoryName());
            viewerCountLabel.setText("👁 0 người xem");
            
            // Preview placeholder
            Label previewLabel = new Label("🎥 Preview\n(Màn hình của bạn sẽ được stream)");
            previewLabel.setStyle("-fx-text-fill: #999999; -fx-font-size: 18px; -fx-alignment: center;");
            previewPane.getChildren().clear();
            previewPane.getChildren().add(previewLabel);
            
            // Initial state
            stopStreamButton.setDisable(true);
            statusLabel.setText("⚪ Chưa bắt đầu phát sóng");
            statusLabel.setStyle("-fx-text-fill: #999999;");
        }
    }
    
    @FXML
    private void handleStartStream() {
        if (stream == null) return;
        
        System.out.println("🎬 Bắt đầu phát sóng stream ID: " + stream.getId());
        
        startStreamButton.setDisable(true);
        startStreamButton.setText("Đang kết nối...");
        
        // First, call API to set stream status to LIVE
        apiClient.goLive(stream.getId())
            .thenAccept(updatedStream -> {
                System.out.println("✅ Stream status set to LIVE");
                
                // Then start actual screen streaming
                new Thread(() -> {
                    try {
                        screenStreamer = new ScreenStreamer();
                        String wsUrl = AppConfig.WS_BASE_URL; // ws://localhost:8080
                        screenStreamer.startStreaming(stream.getId(), wsUrl);
                        
                        Platform.runLater(() -> {
                            isStreaming = true;
                            startStreamButton.setDisable(true);
                            stopStreamButton.setDisable(false);
                            
                            statusLabel.setText("🔴 ĐANG PHÁT SÓNG");
                            statusLabel.setStyle("-fx-text-fill: #ff4444; -fx-font-weight: bold;");
                            
                            // Connect to chat
                            connectToChat();
                            
                            // Simulate viewer count updates
                            startViewerCountSimulation();
                        });
                        
                    } catch (Exception e) {
                        e.printStackTrace();
                        Platform.runLater(() -> {
                            statusLabel.setText("❌ Lỗi kết nối: " + e.getMessage());
                            statusLabel.setStyle("-fx-text-fill: #ff4444;");
                            startStreamButton.setDisable(false);
                            startStreamButton.setText("▶️ Bắt đầu phát sóng");
                        });
                    }
                }).start();
            })
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    statusLabel.setText("❌ Lỗi API: " + throwable.getMessage());
                    statusLabel.setStyle("-fx-text-fill: #ff4444;");
                    startStreamButton.setDisable(false);
                    startStreamButton.setText("▶️ Bắt đầu phát sóng");
                });
                return null;
            });
    }
    
    @FXML
    private void handleStopStream() {
        System.out.println("⏸ Tạm dừng phát sóng");
        
        if (screenStreamer != null) {
            screenStreamer.stopStreaming();
        }
        
        isStreaming = false;
        startStreamButton.setDisable(false);
        stopStreamButton.setDisable(true);
        
        statusLabel.setText("⏸ Đã tạm dừng");
        statusLabel.setStyle("-fx-text-fill: #ffaa00;");
    }
    
    @FXML
    private void handleEndStream() {
        System.out.println("🛑 Kết thúc stream");
        
        if (screenStreamer != null && screenStreamer.isStreaming()) {
            screenStreamer.stopStreaming();
        }
        
        // Disconnect chat
        if (chatClient != null) {
            chatClient.disconnect();
        }
        
        // Call API to end stream
        if (stream != null) {
            apiClient.endStream(stream.getId())
                .thenAccept(updatedStream -> {
                    System.out.println("✅ Stream ended successfully");
                })
                .exceptionally(throwable -> {
                    System.err.println("⚠️ Failed to end stream: " + throwable.getMessage());
                    return null;
                });
        }
        
        try {
            MainApplication.showHomeScreen();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    private void handleBack() {
        if (isStreaming) {
            // Warn user
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.CONFIRMATION);
            alert.setTitle("Xác nhận");
            alert.setHeaderText("Bạn đang phát sóng!");
            alert.setContentText("Quay lại sẽ dừng stream. Bạn có chắc không?");
            
            alert.showAndWait().ifPresent(response -> {
                if (response == javafx.scene.control.ButtonType.OK) {
                    handleEndStream();
                }
            });
        } else {
            try {
                MainApplication.showHomeScreen();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
    
    private void startViewerCountSimulation() {
        // Simulate viewer count (for demo)
        new Thread(() -> {
            int viewers = 0;
            while (isStreaming) {
                try {
                    Thread.sleep(3000);
                    viewers += (int)(Math.random() * 3);
                    final int count = viewers;
                    Platform.runLater(() -> {
                        if (isStreaming) {
                            viewerCountLabel.setText("👁 " + count + " người xem");
                        }
                    });
                } catch (InterruptedException e) {
                    break;
                }
            }
        }).start();
    }
    
    private void connectToChat() {
        new Thread(() -> {
            try {
                chatClient = new ChatClient();
                chatClient.setOnMessageReceived(this::displayChatMessage);
                
                String wsUrl = AppConfig.WS_BASE_URL;
                chatClient.connect(stream.getId(), wsUrl);
                
                Platform.runLater(() -> {
                    addSystemMessage("💬 Chat đã kết nối");
                });
                
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }
    
    @FXML
    private void handleSendMessage() {
        String message = chatInput.getText().trim();
        
        if (message.isEmpty() || chatClient == null || !chatClient.isConnected()) {
            return;
        }
        
        // Send message (server will broadcast back)
        chatClient.sendMessage(message);
        
        // Clear input
        chatInput.clear();
    }
    
    private void displayChatMessage(ChatMessage msg) {
        VBox messageBox = new VBox(2);
        messageBox.setPadding(new Insets(5));
        messageBox.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 6; -fx-border-color: #EAEAEA; -fx-border-radius: 6;");
        
        // Username
        Label usernameLabel = new Label(msg.getDisplayName() != null ? msg.getDisplayName() : "Anonymous");
        usernameLabel.setStyle("-fx-text-fill: #FF8C00; -fx-font-weight: bold; -fx-font-size: 11px;");
        
        // Message
        TextFlow messageFlow = new TextFlow();
        Text messageText = new Text(msg.getMessage());
        messageText.setStyle("-fx-fill: #1A1A1A; -fx-font-size: 11px;");
        messageFlow.getChildren().add(messageText);
        messageFlow.setPrefWidth(240);
        
        messageBox.getChildren().addAll(usernameLabel, messageFlow);
        
        chatMessagesBox.getChildren().add(messageBox);
        
        // Auto-scroll to bottom
        Platform.runLater(() -> {
            chatScrollPane.setVvalue(1.0);
        });
    }
    
    private void addSystemMessage(String message) {
        Label systemLabel = new Label(message);
        systemLabel.setStyle("-fx-text-fill: #999999; -fx-font-size: 10px; -fx-font-style: italic;");
        systemLabel.setPadding(new Insets(5));
        
        chatMessagesBox.getChildren().add(systemLabel);
    }
}

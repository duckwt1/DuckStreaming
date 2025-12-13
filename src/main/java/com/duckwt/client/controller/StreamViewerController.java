package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.config.AppConfig;
import com.duckwt.client.model.ChatMessage;
import com.duckwt.client.model.StreamInfo;
import com.duckwt.client.service.ApiClient;
import com.duckwt.client.streaming.ChatClient;
import com.duckwt.client.streaming.StreamViewer;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.io.IOException;

/**
 * Stream Viewer Controller
 */
public class StreamViewerController {
    
    @FXML private Label titleLabel;
    @FXML private Label streamerLabel;
    @FXML private Label viewerCountLabel;
    @FXML private Label categoryLabel;
    @FXML private StackPane videoPane;
    @FXML private Button backButton;
    @FXML private Label statusLabel;
    @FXML private VBox chatMessagesBox;
    @FXML private ScrollPane chatScrollPane;
    @FXML private TextField chatInput;
    
    private StreamInfo stream;
    private StreamViewer streamViewer;
    private ChatClient chatClient;
    private ImageView videoView;
    private final ApiClient apiClient = ApiClient.getInstance();
    
    public void setStream(StreamInfo stream) {
        this.stream = stream;
        updateUI();
        connectToStream();
        connectToChat();
    }
    
    private void updateUI() {
        if (stream != null) {
            titleLabel.setText(stream.getTitle());
            streamerLabel.setText(stream.getStreamerDisplayName());
            viewerCountLabel.setText("👁 " + stream.getViewerCount() + " đang xem");
            categoryLabel.setText(stream.getCategoryName());
            
            // Setup video view
            videoView = new ImageView();
            videoView.setPreserveRatio(true);
            videoView.fitWidthProperty().bind(videoPane.widthProperty());
            videoView.fitHeightProperty().bind(videoPane.heightProperty());
            
            videoPane.getChildren().clear();
            videoPane.getChildren().add(videoView);
            
            // Initial status
            statusLabel.setText("Đang kết nối...");
            statusLabel.setStyle("-fx-text-fill: #ffaa00;");
        }
    }
    
    private void connectToStream() {
        new Thread(() -> {
            try {
                streamViewer = new StreamViewer(videoView);
                
                streamViewer.setOnConnected(() -> {
                    statusLabel.setText("🔴 LIVE");
                    statusLabel.setStyle("-fx-text-fill: #ff4444; -fx-font-weight: bold;");
                });
                
                streamViewer.setOnDisconnected(() -> {
                    statusLabel.setText("Stream đã kết thúc");
                    statusLabel.setStyle("-fx-text-fill: #999999;");
                });
                
                streamViewer.setOnError(() -> {
                    statusLabel.setText("❌ Lỗi kết nối");
                    statusLabel.setStyle("-fx-text-fill: #ff4444;");
                });
                
                String wsUrl = AppConfig.WS_BASE_URL; // ws://localhost:8080
                streamViewer.connectToStream(stream.getId(), wsUrl);
                
            } catch (Exception e) {
                e.printStackTrace();
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("❌ Không thể kết nối: " + e.getMessage());
                    statusLabel.setStyle("-fx-text-fill: #ff4444;");
                });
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
                
                // Add welcome message
                javafx.application.Platform.runLater(() -> {
                    addSystemMessage("Chào mừng đến với chat!");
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
        
        // Send message (server will broadcast back to all including sender)
        chatClient.sendMessage(message);
        
        // Clear input
        chatInput.clear();
    }
    
    private void displayChatMessage(ChatMessage msg) {
        VBox messageBox = new VBox(2);
        messageBox.setPadding(new Insets(5));
        messageBox.setStyle("-fx-background-color: #1a1a1a; -fx-background-radius: 6;");
        
        // Username
        Label usernameLabel = new Label(msg.getDisplayName() != null ? msg.getDisplayName() : "Anonymous");
        usernameLabel.setStyle("-fx-text-fill: #00bcd4; -fx-font-weight: bold; -fx-font-size: 12px;");
        
        // Message
        TextFlow messageFlow = new TextFlow();
        Text messageText = new Text(msg.getMessage());
        messageText.setStyle("-fx-fill: #cccccc; -fx-font-size: 12px;");
        messageFlow.getChildren().add(messageText);
        messageFlow.setPrefWidth(260);
        
        messageBox.getChildren().addAll(usernameLabel, messageFlow);
        
        chatMessagesBox.getChildren().add(messageBox);
        
        // Auto-scroll to bottom
        javafx.application.Platform.runLater(() -> {
            chatScrollPane.setVvalue(1.0);
        });
    }
    
    private void addSystemMessage(String message) {
        Label systemLabel = new Label(message);
        systemLabel.setStyle("-fx-text-fill: #999999; -fx-font-size: 11px; -fx-font-style: italic;");
        systemLabel.setPadding(new Insets(5));
        
        chatMessagesBox.getChildren().add(systemLabel);
    }
    
    @FXML
    private void handleBack() {
        // Disable button to prevent double-click
        backButton.setDisable(true);
        
        // Disconnect in background thread to avoid blocking UI
        new Thread(() -> {
            try {
                if (streamViewer != null) {
                    streamViewer.disconnect();
                }
                if (chatClient != null) {
                    chatClient.disconnect();
                }
            } catch (Exception e) {
                System.err.println("Error disconnecting: " + e.getMessage());
            }
            
            // Navigate back on JavaFX thread
            javafx.application.Platform.runLater(() -> {
                try {
                    MainApplication.showHomeScreen();
                } catch (IOException e) {
                    e.printStackTrace();
                    backButton.setDisable(false);
                }
            });
        }).start();
    }
}

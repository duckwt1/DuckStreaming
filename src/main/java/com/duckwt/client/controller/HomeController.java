package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.config.AppConfig;
import com.duckwt.client.model.Category;
import com.duckwt.client.model.StreamInfo;
import com.duckwt.client.service.ApiClient;
import com.duckwt.client.streaming.StreamListUpdater;
import com.duckwt.client.streaming.NotificationClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;

/**
 * Home Screen Controller
 */
public class HomeController {
    
    @FXML private Label usernameLabel;
    @FXML private Button goLiveButton;
    @FXML private Button refreshButton;
    @FXML private ListView<String> categoryListView;
    @FXML private GridPane streamGridPane;
    
    private final ApiClient apiClient = ApiClient.getInstance();
    private List<StreamInfo> currentStreams;
    private List<Category> categories;
    private StreamListUpdater streamUpdater; // WebSocket for real-time updates
    private NotificationClient notificationClient; // WebSocket for notifications
    
    @FXML
    private void initialize() {
        // Set username
        if (apiClient.getCurrentUser() != null) {
            usernameLabel.setText(apiClient.getCurrentUser().getDisplayName());
        }
        
        // Load categories
        loadCategories();
        
        // Load streams
        loadStreams();
        
        // Connect WebSocket for real-time updates (replaces polling!)
        connectStreamUpdates();
        
        // Connect notifications
        connectNotifications();
        
        // Setup category selection
        categoryListView.getSelectionModel().selectedItemProperty().addListener(
            (obs, oldVal, newVal) -> {
                if (newVal != null && !newVal.equals("Tất cả")) {
                    filterStreamsByCategory(newVal);
                } else {
                    loadStreams();
                }
            }
        );
    }
    
    private void connectStreamUpdates() {
        streamUpdater = new StreamListUpdater();
        streamUpdater.setOnRefresh(() -> {
            System.out.println("🔄 Real-time update received - refreshing streams");
            loadStreams();
        });
        
        // Connect to WebSocket (backend will push updates when streams change)
        new Thread(() -> {
            try {
                streamUpdater.connect(AppConfig.WS_BASE_URL);
            } catch (Exception e) {
                System.err.println("⚠️ Failed to connect stream updates: " + e.getMessage());
                System.err.println("💡 Falling back to manual refresh");
            }
        }).start();
    }
    
    private void connectNotifications() {
        if (apiClient.getCurrentUser() == null) return;
        
        notificationClient = new NotificationClient();
        notificationClient.setOnNotificationReceived(notification -> {
            if ("STREAMER_LIVE".equals(notification.getType())) {
                showNotification(notification.getStreamerName() + " is now live!", notification.getStreamTitle());
                loadStreams(); // Refresh stream list
            }
        });
        
        new Thread(() -> {
            try {
                notificationClient.connect(apiClient.getCurrentUser().getId(), AppConfig.WS_BASE_URL);
            } catch (Exception e) {
                System.err.println("⚠️ Failed to connect notifications: " + e.getMessage());
            }
        }).start();
    }
    
    private void showNotification(String title, String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("🔔 Notification");
            alert.setHeaderText(title);
            alert.setContentText(message);
            alert.show();
        });
    }
    
    @FXML
    private void handleGoLive() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/duckwt/client/view/golive-dialog.fxml"));
            Parent root = loader.load();
            
            Stage dialog = new Stage();
            dialog.setTitle("Bắt đầu phát sóng");
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.initOwner(MainApplication.getPrimaryStage());
            dialog.setScene(new Scene(root));
            
            GoLiveDialogController controller = loader.getController();
            controller.setDialogStage(dialog);
            controller.setOnSuccess(streamInfo -> {
                loadStreams(); // Refresh streams after going live
            });
            
            dialog.showAndWait();
        } catch (IOException e) {
            showError("Lỗi mở dialog: " + e.getMessage());
        }
    }
    
    @FXML
    private void handleRefresh() {
        loadStreams();
    }
    
    @FXML
    private void handleLogout() {
        // Disconnect WebSocket
        if (streamUpdater != null) {
            streamUpdater.disconnect();
        }
        
        apiClient.logout();
        try {
            MainApplication.showLoginScreen();
        } catch (IOException e) {
            showError("Lỗi đăng xuất: " + e.getMessage());
        }
    }
    
    private void loadCategories() {
        apiClient.getAllCategories()
            .thenAccept(cats -> Platform.runLater(() -> {
                this.categories = cats;
                categoryListView.getItems().clear();
                categoryListView.getItems().add("Tất cả");
                cats.forEach(cat -> categoryListView.getItems().add(cat.getName()));
                categoryListView.getSelectionModel().selectFirst();
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    categoryListView.getItems().clear();
                    categoryListView.getItems().add("Tất cả");
                    categoryListView.getSelectionModel().selectFirst();
                });
                return null;
            });
    }
    
    private void loadStreams() {
        apiClient.getLiveStreams()
            .thenAccept(streams -> Platform.runLater(() -> {
                this.currentStreams = streams;
                displayStreams(streams);
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> showError("Lỗi tải streams: " + throwable.getMessage()));
                return null;
            });
    }
    
    private void filterStreamsByCategory(String categoryName) {
        Category category = categories.stream()
            .filter(c -> c.getName().equals(categoryName))
            .findFirst()
            .orElse(null);
        
        if (category != null) {
            apiClient.getStreamsByCategory(category.getId())
                .thenAccept(streams -> Platform.runLater(() -> {
                    this.currentStreams = streams;
                    displayStreams(streams);
                }))
                .exceptionally(throwable -> {
                    Platform.runLater(() -> showError("Lỗi tải streams: " + throwable.getMessage()));
                    return null;
                });
        }
    }
    
    private void displayStreams(List<StreamInfo> streams) {
        streamGridPane.getChildren().clear();
        
        if (streams == null || streams.isEmpty()) {
            Label noStreams = new Label("Không có stream nào đang live");
            noStreams.setStyle("-fx-text-fill: #999999; -fx-font-size: 16px;");
            streamGridPane.add(noStreams, 0, 0);
            return;
        }
        
        // Filter LIVE streams only (client-side safety check)
        List<StreamInfo> liveStreams = streams.stream()
            .filter(s -> "LIVE".equals(s.getStatus()))
            .toList();
        
        if (liveStreams.isEmpty()) {
            Label noStreams = new Label("Không có stream nào đang live");
            noStreams.setStyle("-fx-text-fill: #999999; -fx-font-size: 16px;");
            streamGridPane.add(noStreams, 0, 0);
            return;
        }
        
        int col = 0;
        int row = 0;
        
        for (StreamInfo stream : liveStreams) {
            VBox streamCard = createStreamCard(stream);
            streamGridPane.add(streamCard, col, row);
            
            col++;
            if (col >= 3) { // 3 columns
                col = 0;
                row++;
            }
        }
    }
    
    private VBox createStreamCard(StreamInfo stream) {
        VBox card = new VBox(10);
        card.setPrefSize(280, 200);
        card.setStyle("-fx-background-color: #2a2a2a; -fx-background-radius: 8; -fx-padding: 15; -fx-cursor: hand;");
        
        // Thumbnail with image
        StackPane thumbnail = new StackPane();
        thumbnail.setPrefSize(250, 140);
        thumbnail.setStyle("-fx-background-color: #1a1a1a; -fx-background-radius: 6;");
        
        // Load thumbnail image if available
        if (stream.getThumbnailUrl() != null && !stream.getThumbnailUrl().isEmpty()) {
            try {
                String imageUrl = AppConfig.API_BASE_URL.replace("/api", "") + stream.getThumbnailUrl();
                System.out.println("🖼️ Loading thumbnail: " + imageUrl);
                javafx.scene.image.Image image = new javafx.scene.image.Image(imageUrl, true);
                
                // Add error handler
                image.errorProperty().addListener((observable, oldValue, newValue) -> {
                    if (newValue) {
                        System.err.println("❌ Image load failed for: " + imageUrl);
                        System.err.println("   Exception: " + image.getException());
                    }
                });
                
                // Add progress listener
                image.progressProperty().addListener((observable, oldValue, newValue) -> {
                    System.out.println("📊 Image load progress: " + (newValue.doubleValue() * 100) + "%");
                });
                
                javafx.scene.image.ImageView imageView = new javafx.scene.image.ImageView(image);
                imageView.setFitWidth(250);
                imageView.setFitHeight(140);
                imageView.setPreserveRatio(false);
                imageView.setStyle("-fx-background-radius: 6;");
                
                // Add to thumbnail FIRST (before LIVE labels)
                thumbnail.getChildren().add(0, imageView);
            } catch (Exception e) {
                // Fallback to placeholder if image fails to load
                System.err.println("❌ Failed to load thumbnail: " + e.getMessage());
                e.printStackTrace();
            }
        } else {
            System.out.println("ℹ️ Stream " + stream.getId() + " has no thumbnail");
        }
        
        Label liveLabel = new Label("🔴 LIVE");
        liveLabel.setStyle("-fx-background-color: #ff4444; -fx-text-fill: white; " +
                          "-fx-padding: 4 8; -fx-font-size: 11px; -fx-font-weight: bold; " +
                          "-fx-background-radius: 4;");
        StackPane.setAlignment(liveLabel, Pos.TOP_LEFT);
        StackPane.setMargin(liveLabel, new Insets(8));
        
        Label viewerCount = new Label("👁 " + stream.getViewerCount());
        viewerCount.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: white; " +
                           "-fx-padding: 4 8; -fx-font-size: 11px; -fx-background-radius: 4;");
        StackPane.setAlignment(viewerCount, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(viewerCount, new Insets(8));
        
        thumbnail.getChildren().addAll(liveLabel, viewerCount);
        
        // Stream info
        Label titleLabel = new Label(stream.getTitle());
        titleLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
        titleLabel.setWrapText(true);
        titleLabel.setMaxWidth(250);
        
        Label streamerLabel = new Label(stream.getStreamerDisplayName());
        streamerLabel.setStyle("-fx-text-fill: #999999; -fx-font-size: 12px;");
        
        Label categoryLabel = new Label(stream.getCategoryName());
        categoryLabel.setStyle("-fx-text-fill: #00bcd4; -fx-font-size: 11px;");
        
        card.getChildren().addAll(thumbnail, titleLabel, streamerLabel, categoryLabel);
        
        // Click handler
        card.setOnMouseClicked(event -> handleStreamClick(stream));
        
        // Hover effect
        card.setOnMouseEntered(e -> card.setStyle(
            "-fx-background-color: #3a3a3a; -fx-background-radius: 8; -fx-padding: 15; -fx-cursor: hand;"
        ));
        card.setOnMouseExited(e -> card.setStyle(
            "-fx-background-color: #2a2a2a; -fx-background-radius: 8; -fx-padding: 15; -fx-cursor: hand;"
        ));
        
        return card;
    }
    
    private void handleStreamClick(StreamInfo stream) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/duckwt/client/view/stream-viewer.fxml"));
            Parent root = loader.load();
            
            StreamViewerController controller = loader.getController();
            controller.setStream(stream);
            
            Scene scene = new Scene(root, 1200, 800);
            MainApplication.getPrimaryStage().setScene(scene);
        } catch (IOException e) {
            showError("Lỗi mở stream: " + e.getMessage());
        }
    }
    
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Lỗi");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

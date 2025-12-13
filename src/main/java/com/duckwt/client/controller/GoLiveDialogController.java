package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.model.Category;
import com.duckwt.client.model.StreamInfo;
import com.duckwt.client.service.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/**
 * Go Live Dialog Controller
 */
public class GoLiveDialogController {
    
    @FXML private TextField titleField;
    @FXML private TextArea descriptionArea;
    @FXML private ComboBox<String> categoryCombo;
    @FXML private Button createButton;
    @FXML private Button cancelButton;
    @FXML private Button selectThumbnailButton;
    @FXML private Label messageLabel;
    @FXML private Label thumbnailLabel;
    @FXML private StackPane thumbnailPreview;
    
    private final ApiClient apiClient = ApiClient.getInstance();
    private Stage dialogStage;
    private Consumer<StreamInfo> onSuccess;
    private List<Category> categories;
    private File selectedThumbnail;
    
    @FXML
    private void initialize() {
        loadCategories();
    }
    
    public void setDialogStage(Stage dialogStage) {
        this.dialogStage = dialogStage;
    }
    
    public void setOnSuccess(Consumer<StreamInfo> onSuccess) {
        this.onSuccess = onSuccess;
    }
    
    private void loadCategories() {
        apiClient.getAllCategories()
            .thenAccept(cats -> Platform.runLater(() -> {
                this.categories = cats;
                categoryCombo.getItems().clear();
                cats.forEach(cat -> categoryCombo.getItems().add(cat.getName()));
                if (!cats.isEmpty()) {
                    categoryCombo.getSelectionModel().selectFirst();
                }
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    // Default categories if API fails
                    categoryCombo.getItems().addAll("Gaming", "Music", "Talk Shows", "Just Chatting", "Education");
                    categoryCombo.getSelectionModel().selectFirst();
                });
                return null;
            });
    }
    
    @FXML
    private void handleSelectThumbnail() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Ảnh thumbnail cho stream");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("Images", "*.jpg", "*.jpeg", "*.png", "*.gif")
        );
        
        File file = fileChooser.showOpenDialog(dialogStage);
        if (file != null) {
            selectedThumbnail = file;
            thumbnailLabel.setText(file.getName());
            thumbnailLabel.setStyle("-fx-text-fill: #4caf50; -fx-font-size: 12px;");
            
            // Show preview
            try {
                Image image = new Image(file.toURI().toString());
                ImageView imageView = new ImageView(image);
                imageView.setPreserveRatio(true);
                imageView.setFitWidth(200);
                imageView.setFitHeight(120);
                
                thumbnailPreview.getChildren().clear();
                thumbnailPreview.getChildren().add(imageView);
                thumbnailPreview.setVisible(true);
            } catch (Exception e) {
                showError("Ảnh không hợp lệ!");
            }
        }
    }
    
    @FXML
    private void handleCreate() {
        String title = titleField.getText().trim();
        String description = descriptionArea.getText().trim();
        String categoryName = categoryCombo.getValue();
        
        // Validation
        if (title.isEmpty()) {
            showError("Vui lòng nhập tiêu đề!");
            return;
        }
        
        if (categoryName == null) {
            showError("Vui lòng chọn danh mục!");
            return;
        }
        
        // Find category ID
        Category category = categories.stream()
            .filter(c -> c.getName().equals(categoryName))
            .findFirst()
            .orElse(null);
        
        if (category == null) {
            showError("Danh mục không hợp lệ!");
            return;
        }
        
        // Disable button
        createButton.setDisable(true);
        createButton.setText("Đang tạo...");
        hideMessage();
        
        // Create stream
        apiClient.createStream(title, description, category.getId())
            .thenCompose(streamInfo -> {
                // Upload thumbnail if selected
                if (selectedThumbnail != null) {
                    System.out.println("📷 Uploading thumbnail for stream " + streamInfo.getId());
                    return apiClient.uploadThumbnail(streamInfo.getId(), selectedThumbnail)
                        .thenApply(thumbnailUrl -> {
                            System.out.println("✅ Thumbnail uploaded: " + thumbnailUrl);
                            streamInfo.setThumbnailUrl(thumbnailUrl);
                            return streamInfo;
                        });
                } else {
                    return java.util.concurrent.CompletableFuture.completedFuture(streamInfo);
                }
            })
            .thenAccept(streamInfo -> Platform.runLater(() -> {
                showSuccess("Tạo stream thành công! Đang chuyển...");
                
                // Wait a bit then navigate to broadcast screen
                new Thread(() -> {
                    try {
                        Thread.sleep(800);
                        Platform.runLater(() -> {
                            try {
                                dialogStage.close();
                                MainApplication.showBroadcastScreen(streamInfo);
                                
                                if (onSuccess != null) {
                                    onSuccess.accept(streamInfo);
                                }
                            } catch (IOException e) {
                                e.printStackTrace();
                                showError("Lỗi chuyển màn hình: " + e.getMessage());
                            }
                        });
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }).start();
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    showError("Đã có lỗi: " + throwable.getMessage());
                    createButton.setDisable(false);
                    createButton.setText("Tạo Stream");
                });
                throwable.printStackTrace();
                return null;
            });
    }
    
    @FXML
    private void handleCancel() {
        dialogStage.close();
    }
    
    private void showError(String message) {
        messageLabel.setText(message);
        messageLabel.setStyle("-fx-text-fill: #ff5555; -fx-font-size: 13px;");
        messageLabel.setVisible(true);
    }
    
    private void showSuccess(String message) {
        messageLabel.setText(message);
        messageLabel.setStyle("-fx-text-fill: #4caf50; -fx-font-size: 13px;");
        messageLabel.setVisible(true);
    }
    
    private void hideMessage() {
        messageLabel.setVisible(false);
    }
}

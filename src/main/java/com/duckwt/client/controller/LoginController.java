package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.model.User;
import com.duckwt.client.service.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.io.IOException;

/**
 * Login Screen Controller
 */
public class LoginController {
    
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Hyperlink registerLink;
    @FXML private Label messageLabel;
    
    private final ApiClient apiClient = ApiClient.getInstance();
    
    @FXML
    private void initialize() {
        // Add Enter key handler for password field
        passwordField.setOnAction(event -> handleLogin());
    }
    
    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        
        // Validation
        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }
        
        // Disable button during login
        loginButton.setDisable(true);
        loginButton.setText("Đang đăng nhập...");
        hideMessage();
        
        // Call API
        apiClient.login(username, password)
            .thenAccept(user -> Platform.runLater(() -> {
                // Login successful
                showSuccess("Đăng nhập thành công!");
                
                // Navigate to home screen
                try {
                    MainApplication.showHomeScreen();
                } catch (IOException e) {
                    showError("Lỗi tải giao diện: " + e.getMessage());
                }
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    showError("Đăng nhập thất bại: " + throwable.getMessage());
                    loginButton.setDisable(false);
                    loginButton.setText("Đăng nhập");
                });
                return null;
            });
    }
    
    @FXML
    private void handleSwitchToRegister() {
        try {
            MainApplication.showRegisterScreen();
        } catch (IOException e) {
            showError("Lỗi tải giao diện: " + e.getMessage());
        }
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

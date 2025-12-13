package com.duckwt.client.controller;

import com.duckwt.client.MainApplication;
import com.duckwt.client.model.RegisterRequest;
import com.duckwt.client.service.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.io.IOException;

/**
 * Register Screen Controller
 */
public class RegisterController {
    
    @FXML private TextField usernameField;
    @FXML private TextField emailField;
    @FXML private TextField displayNameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Button registerButton;
    @FXML private Hyperlink loginLink;
    @FXML private Label messageLabel;
    
    private final ApiClient apiClient = ApiClient.getInstance();
    
    @FXML
    private void initialize() {
        // Add Enter key handler
        confirmPasswordField.setOnAction(event -> handleRegister());
    }
    
    @FXML
    private void handleRegister() {
        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String displayName = displayNameField.getText().trim();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();
        
        // Validation
        if (username.isEmpty() || email.isEmpty() || displayName.isEmpty() || 
            password.isEmpty() || confirmPassword.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }
        
        if (!password.equals(confirmPassword)) {
            showError("Mật khẩu xác nhận không khớp!");
            return;
        }
        
        if (password.length() < 6) {
            showError("Mật khẩu phải có ít nhất 6 ký tự!");
            return;
        }
        
        if (!email.contains("@")) {
            showError("Email không hợp lệ!");
            return;
        }
        
        // Disable button during registration
        registerButton.setDisable(true);
        registerButton.setText("Đang đăng ký...");
        hideMessage();
        
        // Create request
        RegisterRequest request = new RegisterRequest(username, email, password, displayName);
        
        // Call API
        apiClient.register(request)
            .thenAccept(user -> Platform.runLater(() -> {
                // Registration successful
                showSuccess("Đăng ký thành công! Vui lòng đăng nhập.");
                
                // Wait 2 seconds then switch to login
                new Thread(() -> {
                    try {
                        Thread.sleep(2000);
                        Platform.runLater(() -> {
                            try {
                                MainApplication.showLoginScreen();
                            } catch (IOException e) {
                                showError("Lỗi tải giao diện: " + e.getMessage());
                            }
                        });
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }).start();
            }))
            .exceptionally(throwable -> {
                Platform.runLater(() -> {
                    showError("Đăng ký thất bại: " + throwable.getMessage());
                    registerButton.setDisable(false);
                    registerButton.setText("Đăng ký");
                });
                return null;
            });
    }
    
    @FXML
    private void handleSwitchToLogin() {
        try {
            MainApplication.showLoginScreen();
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

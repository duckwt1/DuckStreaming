package com.duckwt.client;

import com.duckwt.client.config.AppConfig;
import com.duckwt.client.controller.BroadcastController;
import com.duckwt.client.model.StreamInfo;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * DuckStream - Livestream Platform Client
 * JavaFX Main Application
 */
public class
MainApplication extends Application {
    
    private static Stage primaryStage;
    
    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        
        // Print configuration
        AppConfig.printConfig();
        
        // Load login screen
        showLoginScreen();
        
        primaryStage.setTitle("DuckStream - Livestream Platform");
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(600);
        primaryStage.show();
    }
    
    /**
     * Show login screen
     */
    public static void showLoginScreen() throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApplication.class.getResource("view/login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
    }
    
    /**
     * Show register screen
     */
    public static void showRegisterScreen() throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApplication.class.getResource("view/register.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
    }
    
    /**
     * Show home screen
     */
    public static void showHomeScreen() throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApplication.class.getResource("view/home.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
    }
    
    /**
     * Show broadcast screen (streamer side)
     */
    public static void showBroadcastScreen(StreamInfo stream) throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApplication.class.getResource("view/broadcast.fxml"));
        Parent root = loader.load();
        
        BroadcastController controller = loader.getController();
        controller.setStream(stream);
        
        Scene scene = new Scene(root, 1400, 900);
        primaryStage.setScene(scene);
    }
    
    public static Stage getPrimaryStage() {
        return primaryStage;
    }
    
    public static void main(String[] args) {
        launch();
    }
}

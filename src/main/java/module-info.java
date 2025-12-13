module com.duckwt.client {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.media;
    requires javafx.web;

    requires okhttp3;
    requires com.google.gson;
    requires static lombok;
    
    // JavaFX Swing integration (for SwingFXUtils.toFXImage)
    requires javafx.swing;
    
    // Audio/Video (for Robot, AudioSystem)
    requires java.desktop;
    requires tyrus.standalone.client;

    opens com.duckwt.client to javafx.fxml;
    opens com.duckwt.client.controller to javafx.fxml;
    opens com.duckwt.client.model to com.google.gson;
    
    exports com.duckwt.client;
    exports com.duckwt.client.controller;
    exports com.duckwt.client.model;
    exports com.duckwt.client.service;
    exports com.duckwt.client.config;
    exports com.duckwt.client.streaming;
}

package com.duckwt.client.streaming;

import jakarta.websocket.*;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Stream Viewer using WebSocket (JavaFX compatible)
 * Receives video + audio from streamer and displays/plays them
 */
public class StreamViewer {

    private Session session;
    private SourceDataLine audioOutput;
    private volatile boolean connected = false;
    private ImageView videoView;
    private Runnable onConnected;
    private Runnable onDisconnected;
    private Runnable onError;

    public StreamViewer(ImageView videoView) {
        this.videoView = videoView;
    }

    /**
     * Connect to stream and start receiving video/audio
     */
    public void connectToStream(Long streamId, String serverUrl) {
        try {
            String wsUrl = serverUrl + "/stream/" + streamId + "?role=viewer";
            System.out.println("🔗 Connecting to: " + wsUrl);

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            container.setDefaultMaxBinaryMessageBufferSize(2 * 1024 * 1024); // 2MB
            container.setDefaultMaxTextMessageBufferSize(2 * 1024 * 1024);

            CountDownLatch latch = new CountDownLatch(1);

            session = container.connectToServer(new Endpoint() {
                @Override
                public void onOpen(Session session, EndpointConfig config) {
                    if (connected) return; // Prevent duplicate connections

                    connected = true;
                    System.out.println("✅ Viewer connected to stream");
                    latch.countDown();

                    initAudioOutput();

                    if (onConnected != null) {
                        Platform.runLater(onConnected);
                    }

                    // Handle binary messages (video/audio)
                    session.addMessageHandler(new MessageHandler.Whole<ByteBuffer>() {
                        @Override
                        public void onMessage(ByteBuffer buffer) {
                            handleMessage(buffer);
                        }
                    });

                    // Handle text messages (status updates)
                    session.addMessageHandler(new MessageHandler.Whole<String>() {
                        @Override
                        public void onMessage(String message) {
                            System.out.println("Server: " + message);
                        }
                    });
                }

                @Override
                public void onClose(Session session, CloseReason closeReason) {
                    connected = false;
                    System.out.println("❌ Viewer disconnected: " + closeReason.getReasonPhrase());

                    if (audioOutput != null && audioOutput.isOpen()) {
                        audioOutput.drain();
                        audioOutput.stop();
                        audioOutput.close();
                    }

                    if (onDisconnected != null) {
                        Platform.runLater(onDisconnected);
                    }
                }

                @Override
                public void onError(Session session, Throwable throwable) {
                    System.err.println("Viewer error: " + throwable.getMessage());
                    
                    if (onError != null) {
                        Platform.runLater(onError);
                    }
                }
            }, new URI(wsUrl));

            // Wait for connection
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new Exception("Connection timeout");
            }

        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Cannot connect to stream: " + e.getMessage());
            
            if (onError != null) {
                Platform.runLater(onError);
            }
        }
    }

    private void handleMessage(ByteBuffer bytes) {
        if (bytes.remaining() < 5) {
            System.err.println("⚠️ Message too short: " + bytes.remaining() + " bytes");
            return;
        }

        // Read prefix
        byte[] prefix = new byte[5];
        bytes.get(prefix);
        String type = new String(prefix);

        byte[] data = new byte[bytes.remaining()];
        bytes.get(data);

        if ("VIDEO".equals(type)) {
            handleVideoFrame(data);
        } else if ("AUDIO".equals(type)) {
            handleAudioChunk(data);
        }
    }

    private void handleVideoFrame(byte[] imageData) {
        try {
            BufferedImage bufferedImage = ImageIO.read(new ByteArrayInputStream(imageData));

            if (bufferedImage != null) {
                Image fxImage = SwingFXUtils.toFXImage(bufferedImage, null);

                Platform.runLater(() -> {
                    if (videoView != null) {
                        videoView.setImage(fxImage);
                    }
                });
            }

        } catch (Exception e) {
            System.err.println("❌ Video decode error: " + e.getMessage());
        }
    }

    private void handleAudioChunk(byte[] audioData) {
        if (audioOutput != null && audioOutput.isOpen()) {
            audioOutput.write(audioData, 0, audioData.length);
        }
    }

    private void initAudioOutput() {
        try {
            AudioFormat format = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                44100, // Match streamer sample rate
                16,    // Sample size in bits
                1,     // Channels (mono)
                2,     // Frame size
                44100, // Frame rate
                false  // Little endian
            );

            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
            audioOutput = (SourceDataLine) AudioSystem.getLine(info);
            audioOutput.open(format);
            audioOutput.start();

            System.out.println("🔊 Audio output started");

        } catch (Exception e) {
            System.err.println("⚠️ Cannot initialize audio output: " + e.getMessage());
        }
    }

    public void disconnect() {
        System.out.println("🔌 Disconnecting viewer...");
        connected = false;

        // Close audio in separate thread with timeout to avoid blocking
        if (audioOutput != null && audioOutput.isOpen()) {
            new Thread(() -> {
                try {
                    audioOutput.stop(); // Stop immediately
                    audioOutput.close();
                    System.out.println("🔊 Audio closed");
                } catch (Exception e) {
                    System.err.println("Error closing audio: " + e.getMessage());
                }
            }).start();
        }

        // Close WebSocket session
        if (session != null && session.isOpen()) {
            try {
                session.close();
                System.out.println("🔌 WebSocket closed");
            } catch (Exception e) {
                System.err.println("Error closing session: " + e.getMessage());
            }
        }
        
        System.out.println("✅ Viewer disconnected");
    }

    public boolean isConnected() {
        return connected;
    }

    // Event handlers
    public void setOnConnected(Runnable callback) {
        this.onConnected = callback;
    }

    public void setOnDisconnected(Runnable callback) {
        this.onDisconnected = callback;
    }

    public void setOnError(Runnable callback) {
        this.onError = callback;
    }
}

package com.duckwt.client.streaming;

import jakarta.websocket.*;

import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Screen + Audio Streamer using WebSocket (JavaFX compatible)
 * Captures screen and microphone, sends to backend via WebSocket
 */
public class ScreenStreamer {

    private Session session;
    private Robot robot;
    private TargetDataLine microphone;
    private volatile boolean streaming = false;
    private Thread videoThread;
    private Thread audioThread;

    // Stream settings - Optimized for LAN streaming
    private static final int VIDEO_FPS = 20; // Reduced from 30 to reduce lag
    private static final int SCALED_WIDTH = 1280;
    private static final int SCALED_HEIGHT = 720;
    private static final float JPEG_QUALITY = 0.70f; // Reduced from 0.75 for smaller size

    // Audio settings
    private static final int AUDIO_SAMPLE_RATE = 44100;
    private static final int AUDIO_BUFFER_SIZE = 8820;

    /**
     * Start streaming to server
     * @param streamId Stream ID from backend
     * @param serverUrl WebSocket server URL (e.g., ws://localhost:8080)
     */
    public void startStreaming(Long streamId, String serverUrl) throws Exception {
        robot = new Robot();

        String wsUrl = serverUrl + "/stream/" + streamId + "?role=streamer";
        System.out.println("🔗 Connecting to: " + wsUrl);

        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        container.setDefaultMaxBinaryMessageBufferSize(2 * 1024 * 1024); // 2MB
        container.setDefaultMaxTextMessageBufferSize(2 * 1024 * 1024);

        CountDownLatch latch = new CountDownLatch(1);

        session = container.connectToServer(new Endpoint() {
            @Override
            public void onOpen(Session session, EndpointConfig config) {
                System.out.println("✅ Connected to streaming server");
                streaming = true;
                latch.countDown();
                
                session.addMessageHandler(new MessageHandler.Whole<String>() {
                    @Override
                    public void onMessage(String message) {
                        System.out.println("Server: " + message);
                    }
                });
            }

            @Override
            public void onClose(Session session, CloseReason closeReason) {
                System.out.println("❌ Disconnected: " + closeReason.getReasonPhrase());
                streaming = false;
            }

            @Override
            public void onError(Session session, Throwable throwable) {
                System.err.println("WebSocket error: " + throwable.getMessage());
            }
        }, new URI(wsUrl));

        // Wait for connection
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new Exception("Connection timeout");
        }

        startVideoCapture();
        startAudioCapture();
    }

    private void startVideoCapture() {
        Rectangle screenRect = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());

        videoThread = new Thread(() -> {
            long frameTime = 1000 / VIDEO_FPS;

            while (streaming) {
                long startTime = System.currentTimeMillis();

                try {
                    // Capture screen
                    BufferedImage screen = robot.createScreenCapture(screenRect);

                    // Scale image
                    BufferedImage scaledImage = scaleImage(screen, SCALED_WIDTH, SCALED_HEIGHT);

                    // Encode to JPEG
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
                    javax.imageio.ImageWriteParam param = writer.getDefaultWriteParam();
                    param.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(JPEG_QUALITY);

                    writer.setOutput(ImageIO.createImageOutputStream(baos));
                    writer.write(null, new javax.imageio.IIOImage(scaledImage, null, null), param);
                    writer.dispose();

                    byte[] imageBytes = baos.toByteArray();

                    // Send with VIDEO prefix
                    if (session != null && session.isOpen()) {
                        ByteBuffer buffer = ByteBuffer.allocate(imageBytes.length + 5);
                        buffer.put("VIDEO".getBytes());
                        buffer.put(imageBytes);
                        buffer.flip();

                        session.getBasicRemote().sendBinary(buffer);
                    }

                    // Maintain FPS
                    long elapsed = System.currentTimeMillis() - startTime;
                    long sleep = frameTime - elapsed;
                    if (sleep > 0) {
                        Thread.sleep(sleep);
                    }

                } catch (Exception e) {
                    if (streaming) {
                        System.err.println("Video capture error: " + e.getMessage());
                    }
                }
            }
        }, "VideoCapture");

        videoThread.start();
    }

    private void startAudioCapture() {
        audioThread = new Thread(() -> {
            try {
                AudioFormat format = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    AUDIO_SAMPLE_RATE,
                    16,    // Sample size in bits
                    1,     // Channels (mono)
                    2,     // Frame size
                    AUDIO_SAMPLE_RATE,
                    false  // Little endian
                );

                DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

                if (!AudioSystem.isLineSupported(info)) {
                    System.err.println("⚠️ Microphone not supported");
                    return;
                }

                microphone = (TargetDataLine) AudioSystem.getLine(info);
                microphone.open(format);
                microphone.start();

                System.out.println("🎤 Microphone started");

                byte[] audioBuffer = new byte[AUDIO_BUFFER_SIZE];

                while (streaming) {
                    int bytesRead = microphone.read(audioBuffer, 0, audioBuffer.length);

                    if (bytesRead > 0 && session != null && session.isOpen()) {
                        ByteBuffer buffer = ByteBuffer.allocate(bytesRead + 5);
                        buffer.put("AUDIO".getBytes());
                        buffer.put(audioBuffer, 0, bytesRead);
                        buffer.flip();

                        session.getBasicRemote().sendBinary(buffer);
                    }
                }

            } catch (Exception e) {
                if (streaming) {
                    System.err.println("Audio error: " + e.getMessage());
                }
            } finally {
                if (microphone != null) {
                    microphone.stop();
                    microphone.close();
                }
            }
        }, "AudioCapture");

        audioThread.start();
    }

    private BufferedImage scaleImage(BufferedImage original, int targetWidth, int targetHeight) {
        int originalWidth = original.getWidth();
        int originalHeight = original.getHeight();

        double widthRatio = (double) targetWidth / originalWidth;
        double heightRatio = (double) targetHeight / originalHeight;
        double ratio = Math.min(widthRatio, heightRatio);

        int finalWidth = (int) (originalWidth * ratio);
        int finalHeight = (int) (originalHeight * ratio);

        BufferedImage scaled = new BufferedImage(finalWidth, finalHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(original, 0, 0, finalWidth, finalHeight, null);
        g.dispose();

        return scaled;
    }

    public void stopStreaming() {
        streaming = false;

        if (microphone != null && microphone.isOpen()) {
            microphone.stop();
            microphone.close();
        }

        if (session != null && session.isOpen()) {
            try {
                session.close();
            } catch (IOException e) {
                System.err.println("Error closing session: " + e.getMessage());
            }
        }

        if (videoThread != null) {
            videoThread.interrupt();
        }

        if (audioThread != null) {
            audioThread.interrupt();
        }

        System.out.println("📴 Streaming stopped");
    }

    public boolean isStreaming() {
        return streaming;
    }
}

package com.duckwt.client.service;

import com.duckwt.client.config.AppConfig;
import com.duckwt.client.model.*;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import okhttp3.*;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * API Client for backend communication
 */
public class ApiClient {
    private static final String BASE_URL = AppConfig.API_BASE_URL;
    private static ApiClient instance;
    
    private final OkHttpClient client;
    private final Gson gson;
    private String authToken;
    private User currentUser;
    
    private ApiClient() {
        this.client = new OkHttpClient.Builder()
            .followRedirects(true)
            .build();
        this.gson = new Gson();
    }
    
    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }
    
    /**
     * Login user
     */
    public CompletableFuture<User> login(String username, String password) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                LoginRequest loginRequest = new LoginRequest(username, password);
                String json = gson.toJson(loginRequest);
                
                RequestBody body = RequestBody.create(
                    json, 
                    MediaType.parse("application/json")
                );
                
                Request request = new Request.Builder()
                    .url(BASE_URL + "/auth/login")
                    .post(body)
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        
                        // Parse AuthResponse which contains token and user
                        AuthResponse authResponse = gson.fromJson(responseBody, AuthResponse.class);
                        
                        if (authResponse != null && authResponse.getUser() != null) {
                            // Store token
                            this.authToken = authResponse.getToken();
                            
                            // Store user
                            User user = authResponse.getUser();
                            user.setAuthToken(authResponse.getToken());
                            this.currentUser = user;
                            
                            return user;
                        } else {
                            throw new RuntimeException("Invalid response from server");
                        }
                    } else {
                        throw new RuntimeException("Login failed: " + response.code());
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Login error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Register new user
     */
    public CompletableFuture<User> register(RegisterRequest registerRequest) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String json = gson.toJson(registerRequest);
                
                RequestBody body = RequestBody.create(
                    json, 
                    MediaType.parse("application/json")
                );
                
                Request request = new Request.Builder()
                    .url(BASE_URL + "/auth/register")
                    .post(body)
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        
                        // Backend returns UserDTO, convert to User model
                        User user = gson.fromJson(responseBody, User.class);
                        
                        // Store user (but not logged in yet, need to login)
                        return user;
                    } else {
                        throw new RuntimeException("Registration failed: " + response.code());
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Registration error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Get all live streams
     */
    public CompletableFuture<List<StreamInfo>> getLiveStreams() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Request request = new Request.Builder()
                    .url(BASE_URL + "/streams?status=LIVE")
                    .get()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        System.out.println("📡 Live streams API response: " + responseBody.substring(0, Math.min(500, responseBody.length())));
                        List<StreamInfo> streams = gson.fromJson(responseBody, 
                            new TypeToken<List<StreamInfo>>(){}.getType());
                        if (!streams.isEmpty()) {
                            System.out.println("🔍 First stream: ID=" + streams.get(0).getId() + ", StreamerId=" + streams.get(0).getStreamerId());
                        }
                        return streams;
                    } else {
                        throw new RuntimeException("Failed to fetch streams: " + response.code());
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Error fetching streams: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Get all categories
     */
    public CompletableFuture<List<Category>> getAllCategories() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Request request = new Request.Builder()
                    .url(BASE_URL + "/categories")
                    .get()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        return gson.fromJson(response.body().string(), 
                            new TypeToken<List<Category>>(){}.getType());
                    }
                    throw new RuntimeException("Failed to fetch categories");
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Get streams by category (LIVE only)
     */
    public CompletableFuture<List<StreamInfo>> getStreamsByCategory(Long categoryId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Request request = new Request.Builder()
                    .url(BASE_URL + "/streams/category/" + categoryId + "?status=LIVE")
                    .get()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        System.out.println("📺 Streams by category " + categoryId + ": " + responseBody);
                        
                        List<StreamInfo> streams = gson.fromJson(responseBody, 
                            new TypeToken<List<StreamInfo>>(){}.getType());
                        
                        // Client-side filter for LIVE status (double check)
                        if (streams != null) {
                            streams.removeIf(stream -> stream.getStatus() == null || !stream.getStatus().equals("LIVE"));
                            System.out.println("✅ Filtered LIVE streams: " + streams.size());
                        }
                        
                        return streams;
                    }
                    throw new RuntimeException("Failed to fetch streams");
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Create stream
     */
    public CompletableFuture<StreamInfo> createStream(String title, String description, Long categoryId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (currentUser == null) throw new RuntimeException("Not logged in");
                
                // Create request DTO
                CreateStreamRequest request = new CreateStreamRequest();
                request.setUserId(currentUser.getId());
                request.setTitle(title);
                request.setDescription(description);
                request.setCategoryId(categoryId);
                
                String json = gson.toJson(request);
                RequestBody body = RequestBody.create(json, MediaType.parse("application/json"));
                
                Request request2 = new Request.Builder()
                    .url(BASE_URL + "/streams")
                    .post(body)
                    .build();
                
                try (Response response = client.newCall(request2).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        return gson.fromJson(response.body().string(), StreamInfo.class);
                    }
                    throw new RuntimeException("Failed to create stream: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Go live - Set stream status to LIVE
     */
    public CompletableFuture<StreamInfo> goLive(Long streamId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Request request = new Request.Builder()
                    .url(BASE_URL + "/streams/" + streamId + "/go-live")
                    .put(RequestBody.create("", null))
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        System.out.println("✅ Stream is now LIVE! Response: " + responseBody);
                        return gson.fromJson(responseBody, StreamInfo.class);
                    }
                    throw new RuntimeException("Failed to go live: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * End stream
     */
    public CompletableFuture<StreamInfo> endStream(Long streamId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Request request = new Request.Builder()
                    .url(BASE_URL + "/streams/" + streamId + "/end")
                    .put(RequestBody.create("", null))
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        return gson.fromJson(response.body().string(), StreamInfo.class);
                    }
                    throw new RuntimeException("Failed to end stream: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Upload thumbnail for stream
     */
    public CompletableFuture<String> uploadThumbnail(Long streamId, File imageFile) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Build multipart request
                RequestBody fileBody = RequestBody.create(imageFile, MediaType.parse("image/*"));
                
                MultipartBody requestBody = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("thumbnail", imageFile.getName(), fileBody)
                    .build();
                
                Request request = new Request.Builder()
                    .url(BASE_URL + "/streams/" + streamId + "/thumbnail")
                    .post(requestBody)
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String responseBody = response.body().string();
                        // Parse JSON response to get thumbnailUrl
                        @SuppressWarnings("unchecked")
                        Map<String, String> result = gson.fromJson(responseBody, Map.class);
                        return result.get("thumbnailUrl");
                    }
                    throw new RuntimeException("Failed to upload thumbnail: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error uploading thumbnail: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Logout
     */
    public void logout() {
        this.authToken = null;
        this.currentUser = null;
    }
    
    /**
     * Follow a user
     */
    public CompletableFuture<Void> followUser(Long streamerId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (currentUser == null) throw new RuntimeException("Not logged in");
                
                HttpUrl url = HttpUrl.parse(BASE_URL + "/follows").newBuilder()
                    .addQueryParameter("followerId", currentUser.getId().toString())
                    .addQueryParameter("followingId", streamerId.toString())
                    .build();
                
                System.out.println("🔍 Follow URL: " + url);
                
                Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create("", null))
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        System.out.println("✅ Followed user " + streamerId);
                        return null;
                    }
                    throw new RuntimeException("Failed to follow: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Unfollow a user
     */
    public CompletableFuture<Void> unfollowUser(Long streamerId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (currentUser == null) throw new RuntimeException("Not logged in");
                
                HttpUrl url = HttpUrl.parse(BASE_URL + "/follows").newBuilder()
                    .addQueryParameter("followerId", currentUser.getId().toString())
                    .addQueryParameter("followingId", streamerId.toString())
                    .build();
                
                Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        System.out.println("✅ Unfollowed user " + streamerId);
                        return null;
                    }
                    throw new RuntimeException("Failed to unfollow: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    /**
     * Check if following a user
     */
    public CompletableFuture<Boolean> isFollowing(Long streamerId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (currentUser == null) return false;
                
                HttpUrl url = HttpUrl.parse(BASE_URL + "/follows/check").newBuilder()
                    .addQueryParameter("followerId", currentUser.getId().toString())
                    .addQueryParameter("followingId", streamerId.toString())
                    .build();
                
                Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        return gson.fromJson(response.body().string(), Boolean.class);
                    }
                    return false;
                }
            } catch (IOException e) {
                System.err.println("Error checking follow status: " + e.getMessage());
                return false;
            }
        });
    }
    
    /**
     * Get list of users following (streams from followed users)
     */
    public CompletableFuture<List<StreamInfo>> getFollowingStreams() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (currentUser == null) throw new RuntimeException("Not logged in");
                
                // Get list of following users
                Request request = new Request.Builder()
                    .url(BASE_URL + "/follows/following/" + currentUser.getId())
                    .get()
                    .build();
                
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        // For now, return live streams filtered by following
                        // In production, you'd get user IDs from follows then filter streams
                        return getLiveStreams().join();
                    }
                    throw new RuntimeException("Failed to get following: " + response.code());
                }
            } catch (IOException e) {
                throw new RuntimeException("Error: " + e.getMessage(), e);
            }
        });
    }
    
    // Getters
    public User getCurrentUser() {
        return currentUser;
    }
    
    public boolean isLoggedIn() {
        return currentUser != null && authToken != null;
    }
    
    public String getAuthToken() {
        return authToken;
    }
}

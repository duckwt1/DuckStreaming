package com.duckwt.client.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * User model representing authenticated user
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    private Long id;
    private String username;
    private String email;
    private String displayName;
    private String avatarUrl;
    private String bio;
    private boolean isStreamer;
    private boolean isOnline;
    private boolean isVerified;
    private int followerCount;
    private int followingCount;
    private String role; // USER, STREAMER, MODERATOR, ADMIN
    
    // Authentication token (stored client-side)
    private transient String authToken;
}

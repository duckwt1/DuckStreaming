package com.duckwt.client.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat message model
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    private Long id;
    private Long streamId;
    private Long userId;
    private String username;
    private String displayName;
    private String message;
    private String timestamp;
    private String type; // CHAT, SYSTEM, DONATION
}

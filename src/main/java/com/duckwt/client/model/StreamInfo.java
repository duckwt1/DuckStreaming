package com.duckwt.client.model;

import com.google.gson.annotations.SerializedName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * StreamInfo model
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StreamInfo {
    private Long id;
    
    @SerializedName("userId")  // Backend trả về "userId"
    private Long streamerId;   // Client gọi là "streamerId"
    
    private String streamerUsername;
    private String streamerDisplayName;
    private String title;
    private String description;
    private String categoryName;
    private String thumbnailUrl;
    private boolean isLive;
    private int viewerCount;
    private String startedAt;
    private String endedAt;
    private String status;


}

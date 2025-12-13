package com.duckwt.client.model;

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
    private Long streamerId;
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

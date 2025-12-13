package com.duckwt.client.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * CreateStream request payload
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateStreamRequest {
    private Long userId;
    private String title;
    private String description;
    private Long categoryId;
}

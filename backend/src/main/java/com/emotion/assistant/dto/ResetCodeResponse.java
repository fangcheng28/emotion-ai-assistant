package com.emotion.assistant.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResetCodeResponse {

    private String code;

    private long expiresInSeconds;

    private long cooldownSeconds;
}

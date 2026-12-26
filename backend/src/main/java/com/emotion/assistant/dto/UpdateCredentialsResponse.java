package com.emotion.assistant.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UpdateCredentialsResponse {

    private boolean changed;
    private String username;
}

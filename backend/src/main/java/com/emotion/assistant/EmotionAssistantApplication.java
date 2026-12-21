package com.emotion.assistant;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.emotion.assistant.mapper")
public class EmotionAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmotionAssistantApplication.class, args);
    }
}

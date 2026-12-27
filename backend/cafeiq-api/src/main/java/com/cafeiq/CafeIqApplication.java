package com.cafeiq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CafeIqApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeIqApplication.class, args);
    }
}

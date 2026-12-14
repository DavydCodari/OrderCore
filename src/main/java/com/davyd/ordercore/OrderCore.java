package com.davyd.ordercore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OrderCore {
    public static void main(String[] args) {
        SpringApplication.run(OrderCore.class, args);
    }
}

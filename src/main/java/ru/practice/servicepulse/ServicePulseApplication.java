package ru.practice.servicepulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ServicePulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServicePulseApplication.class, args);
    }
}

package com.veridoc.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication {

    public static void main(String[] args) {
        // Debe fijarse antes de SpringApplication.run para que DevTools no cree RestartClassLoader
        // (evita ClassCastException con AWS SDK v2 DynamoDB Enhanced Client)
        System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(BackendApplication.class, args);
    }

}

package com.joutio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;

@ConfigurationPropertiesScan
@SpringBootApplication
@Modulithic(systemName = "Joutio", sharedModules = "shared")
public class JoutioApplication {

    public static void main(String[] args) {
        SpringApplication.run(JoutioApplication.class, args);
    }
}

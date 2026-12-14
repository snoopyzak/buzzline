package io.github.snoopyzak.buzzline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class BuzzlineApplication {
    public static void main(String[] args) {
        SpringApplication.run(BuzzlineApplication.class, args);
    }
}

package com.domaincraft;

import com.domaincraft.domain.service.JavaSkeletonGenerator;
import com.domaincraft.domain.service.ModelValidator;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class DomainCraftApplication {
    public static void main(String[] args) {
        SpringApplication.run(DomainCraftApplication.class, args);
    }

    // The domain stays free of Spring: its services are declared here.
    @Bean ModelValidator modelValidator() { return new ModelValidator(); }
    @Bean JavaSkeletonGenerator javaSkeletonGenerator() { return new JavaSkeletonGenerator(); }
}

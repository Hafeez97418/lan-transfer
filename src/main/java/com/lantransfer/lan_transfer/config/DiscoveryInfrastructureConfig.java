package com.lantransfer.lan_transfer.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DiscoveryInfrastructureConfig {

    @Bean(destroyMethod = "shutdown")
    ExecutorService discoveryExecutor() {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name("udp-discovery-listener-", 0).factory());
    }
}

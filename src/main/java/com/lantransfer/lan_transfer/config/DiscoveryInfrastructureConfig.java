package com.lantransfer.lan_transfer.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DiscoveryInfrastructureConfig {

    @Bean(destroyMethod = "shutdown")
    ExecutorService discoveryExecutor() {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name("udp-discovery-listener-", 0).factory());
    }

    @Bean(destroyMethod = "shutdown")
    ExecutorService transferExecutor(DiscoveryConfig config) {
        int workers = Math.max(5, config.getTransfer().getMaxConcurrentTransfers());
        return new ThreadPoolExecutor(workers, workers, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(Math.max(1, config.getTransfer().getQueueCapacity())),
                Thread.ofPlatform().name("lan-transfer-", 0).factory(),
                new ThreadPoolExecutor.AbortPolicy());
    }

    @Bean(destroyMethod = "shutdown")
    ExecutorService tcpAcceptExecutor() {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name("tcp-file-accept-", 0).factory());
    }
}

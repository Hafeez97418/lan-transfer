package com.lantransfer.lan_transfer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LanTransferApplication {

	public static void main(String[] args) {
		SpringApplication.run(LanTransferApplication.class, args);
	}

}

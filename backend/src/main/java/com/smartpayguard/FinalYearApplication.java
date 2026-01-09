package com.smartpayguard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
@SpringBootApplication
@EnableAsync
public class FinalYearApplication {

	public static void main(String[] args) {
		SpringApplication.run(FinalYearApplication.class, args);
	}

}

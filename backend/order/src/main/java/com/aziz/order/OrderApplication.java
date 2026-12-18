package com.aziz.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.openfeign.EnableFeignClients;

@EnableFeignClients
@ConfigurationPropertiesScan
@SpringBootApplication
public class OrderApplication {
	public static void main(String[] args) {
        SpringApplication app = new SpringApplication(OrderApplication.class);
        app.run(args);
	}
}
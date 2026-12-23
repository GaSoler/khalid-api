package com.khalid;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class KhalidApplication {

	public static void main(String[] args) {
		SpringApplication.run(KhalidApplication.class, args);
	}

}

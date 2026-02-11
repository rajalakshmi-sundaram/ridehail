package com.gocomet.ridehail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import javax.sql.DataSource;

@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.gocomet.ridehail")
public class RidehailApplication {

    public static void main(String[] args) {
        SpringApplication.run(RidehailApplication.class, args);
    }
}
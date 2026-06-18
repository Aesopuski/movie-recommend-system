package com.movie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
@ComponentScan(basePackages = {"com.movie"}) // 显式强制扫描 com.movie 下的所有子包
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

   
}
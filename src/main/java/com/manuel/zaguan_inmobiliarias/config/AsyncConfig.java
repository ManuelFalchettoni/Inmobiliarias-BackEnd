package com.manuel.zaguan_inmobiliarias.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

//Habilita @Async con el executor que Spring Boot configura por defecto (applicationTaskExecutor)
@Configuration
@EnableAsync
public class AsyncConfig {
}

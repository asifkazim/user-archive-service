package com.asif.userarchiveservice.config;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.OpenAPI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(
                new Info()
                        .title("ASIF User Archive Service")
                        .license(new License().name("(C) ASIF Copyright"))
                        .description("The API provides a platform to archive users both in DB and LDAP ")
                        .version("1.0")
        );
    }
}
package com.armshop.arm.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI armOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ARM Watches Shop API")
                .version("1.0")
                .description("""
                        REST API of the ARM Watches Shop.
                        Authentication uses a session cookie: call POST /api/users/login first,
                        then send the JSESSIONID cookie with later requests.
                        Roles: ADMIN, STAFF, CUSTOMER."""));
    }
}

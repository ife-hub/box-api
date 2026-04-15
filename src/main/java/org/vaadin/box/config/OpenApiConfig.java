package org.vaadin.box.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI boxApiOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Box API")
                        .version("1.0")
                        .description("REST API for managing smart delivery boxes, items, batteries, and state transitions.")
                        .contact(new Contact()
                                .name("Your Team")
                                .email("team@example.com")));
    }
}
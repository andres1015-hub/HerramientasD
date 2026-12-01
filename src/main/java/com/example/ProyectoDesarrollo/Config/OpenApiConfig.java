package com.example.ProyectoDesarrollo.Config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI proyectoOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Herramientas de Desarrollo · API")
                        .version("v1")
                        .description("Gestión de inventario, empaquetado, usuarios y reportes.")
                        .contact(new Contact().name("Equipo de desarrollo"))
                        .license(new License().name("Uso interno")))
                .components(new Components().addSecuritySchemes("session",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name("JSESSIONID")
                                .description("Sesión autenticada; incluir también el token CSRF en peticiones de escritura.")));
    }
}

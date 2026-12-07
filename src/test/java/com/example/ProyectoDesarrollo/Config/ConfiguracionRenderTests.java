package com.example.ProyectoDesarrollo.Config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Render entrega la base de datos por piezas (DB_HOST, DB_PORT…) y su URL pública en
 * RENDER_EXTERNAL_URL: application.properties debe armar con ellas la configuración.
 */
class ConfiguracionRenderTests {

    private static StandardEnvironment entorno(Map<String, Object> variables) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addFirst(new MapPropertySource("variables", variables));
        for (PropertySource<?> fuente : new PropertiesPropertySourceLoader()
                .load("application", new ClassPathResource("application.properties"))) {
            env.getPropertySources().addLast(fuente);
        }
        return env;
    }

    @Test
    void conLasVariablesDeRenderSeArmaLaConexionYLaUrlPublica() throws IOException {
        StandardEnvironment env = entorno(Map.of(
                "DB_HOST", "dpg-abc123-a",
                "DB_PORT", "5432",
                "DB_NAME", "proyecto_hdesarrollo",
                "DB_USER", "herramientasd",
                "DB_PASSWORD", "secreta",
                "RENDER_EXTERNAL_URL", "https://herramientasd.onrender.com"));

        assertEquals("jdbc:postgresql://dpg-abc123-a:5432/proyecto_hdesarrollo",
                env.getProperty("spring.datasource.url"));
        assertEquals("herramientasd", env.getProperty("spring.datasource.username"));
        assertEquals("secreta", env.getProperty("spring.datasource.password"));
        assertEquals("https://herramientasd.onrender.com", env.getProperty("app.url-publica"));
    }

    @Test
    void lasVariablesExplicitasTienenPrioridad() throws IOException {
        StandardEnvironment env = entorno(Map.of(
                "SPRING_DATASOURCE_URL", "jdbc:postgresql://otra:5433/otra_bd",
                "DB_HOST", "dpg-abc123-a",
                "APP_URL_PUBLICA", "https://herramientas.midominio.com",
                "RENDER_EXTERNAL_URL", "https://herramientasd.onrender.com"));

        assertEquals("jdbc:postgresql://otra:5433/otra_bd", env.getProperty("spring.datasource.url"));
        assertEquals("https://herramientas.midominio.com", env.getProperty("app.url-publica"));
    }

    @Test
    void sinVariablesSeUsanLosValoresLocales() throws IOException {
        StandardEnvironment env = entorno(Map.of());

        assertEquals("jdbc:postgresql://localhost:5432/Proyecto_HDesarrollo",
                env.getProperty("spring.datasource.url"));
        assertEquals("postgres", env.getProperty("spring.datasource.username"));
        assertEquals("", env.getProperty("app.url-publica"));
    }

    @Test
    void lasTildesDeLosValoresPorDefectoSeLeenBien() throws IOException {
        // Spring Boot lee application.properties como ISO-8859-1.
        assertEquals("Dirección pendiente de registro",
                entorno(Map.of()).getProperty("app.admin-inicial.direccion"));
    }
}

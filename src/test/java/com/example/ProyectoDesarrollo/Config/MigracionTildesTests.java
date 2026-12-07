package com.example.ProyectoDesarrollo.Config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** V4 corrige la dirección mal codificada sin tocar las direcciones reales. */
class MigracionTildesTests {

    @Test
    void corrigeSoloElTextoMalCodificado() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:tildes;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE usuarios (id INT PRIMARY KEY, direccion VARCHAR(255))");
        jdbc.execute("CREATE TABLE detalle_paquete (id INT PRIMARY KEY, direccion_envio VARCHAR(255))");
        String mala = "DirecciÃ³n pendiente de registro";
        String buena = "Dirección pendiente de registro";
        jdbc.update("INSERT INTO usuarios VALUES (1, ?), (2, ?)", mala, "Av. Lima 123");
        jdbc.update("INSERT INTO detalle_paquete VALUES (1, ?), (2, ?)", mala, "Jr. Cusco 45");

        try (Connection con = ds.getConnection()) {
            ScriptUtils.executeSqlScript(con, new org.springframework.core.io.support.EncodedResource(
                    new ClassPathResource("db/migration/V4__corrige_tildes_direccion.sql"),
                    StandardCharsets.UTF_8));
        }

        assertEquals(List.of(buena, "Av. Lima 123"),
                jdbc.queryForList("SELECT direccion FROM usuarios ORDER BY id", String.class));
        assertEquals(List.of(buena, "Jr. Cusco 45"),
                jdbc.queryForList("SELECT direccion_envio FROM detalle_paquete ORDER BY id", String.class));
    }
}

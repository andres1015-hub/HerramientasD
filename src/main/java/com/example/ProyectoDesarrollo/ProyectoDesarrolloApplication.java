package com.example.ProyectoDesarrollo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class ProyectoDesarrolloApplication {

	/** Zona horaria por defecto: la de la operación, no la del servidor (que suele estar en UTC). */
	static final String ZONA_POR_DEFECTO = "America/Lima";

	public static void main(String[] args) {
		aplicarZonaHoraria(System.getenv("APP_ZONA_HORARIA"));
		SpringApplication.run(ProyectoDesarrolloApplication.class, args);
	}

	/**
	 * Fija la zona horaria de la JVM antes de arrancar Spring. Todas las fechas
	 * (LocalDateTime.now()) de pedidos, movimientos y auditoría dependen de ella.
	 */
	static ZoneId aplicarZonaHoraria(String configurada) {
		String id = configurada == null || configurada.isBlank() ? ZONA_POR_DEFECTO : configurada.trim();
		ZoneId zona;
		try {
			zona = ZoneId.of(id);
		} catch (DateTimeException ex) {
			throw new IllegalStateException("APP_ZONA_HORARIA no es una zona horaria válida: " + id, ex);
		}
		TimeZone.setDefault(TimeZone.getTimeZone(zona));
		return zona;
	}
}

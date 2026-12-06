package com.example.ProyectoDesarrollo.Config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Dirección pública de la aplicación (APP_URL_PUBLICA), p. ej. https://herramientas.midominio.com.
 * <p>
 * Se usa para que los códigos QR contengan un enlace completo: así se pueden abrir con la
 * cámara normal del móvil (no solo con el escáner de la app). Se toma de la configuración y
 * nunca de las cabeceras Host / X-Forwarded-Host de la petición, que un cliente puede falsear.
 * Si no está definida, los QR llevan una ruta relativa, válida solo para el escáner de la app.
 */
@Component
public class UrlPublica {

    private static final Logger log = LoggerFactory.getLogger(UrlPublica.class);

    private final String base;

    public UrlPublica(@Value("${app.url-publica:}") String configurada) {
        this.base = normalizar(configurada);
        if (base.isEmpty()) {
            log.warn("APP_URL_PUBLICA no está definida: los QR solo podrán leerse con el escáner de la app.");
        } else if (base.startsWith("http://") && !esLocal(base)) {
            log.warn("APP_URL_PUBLICA usa http://: la cámara del navegador exige HTTPS fuera de localhost.");
        }
    }

    /**
     * Enlace que lleva el QR: abre el pedido y la ventana para confirmar su recepción.
     * Absoluto si hay URL pública, relativo si no.
     */
    public String enlaceRecepcion(long idPaquete) {
        return base + "/operaciones/paquetes?detalle=" + idPaquete + "&recepcion=1";
    }

    public boolean configurada() {
        return !base.isEmpty();
    }

    static String normalizar(String valor) {
        String limpio = valor == null ? "" : valor.trim();
        if (limpio.isEmpty()) {
            return "";
        }
        URI uri;
        try {
            uri = new URI(limpio);
        } catch (URISyntaxException ex) {
            throw new IllegalStateException("APP_URL_PUBLICA no es una URL válida: " + limpio, ex);
        }
        String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!esquema.equals("https") && !esquema.equals("http")) {
            throw new IllegalStateException("APP_URL_PUBLICA debe empezar por https:// (o http:// en local): " + limpio);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalStateException("APP_URL_PUBLICA debe incluir el dominio: " + limpio);
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getRawUserInfo() != null) {
            throw new IllegalStateException("APP_URL_PUBLICA solo puede tener esquema, dominio, puerto y ruta: " + limpio);
        }
        String ruta = uri.getRawPath() == null ? "" : uri.getRawPath().replaceAll("/+$", "");
        String puerto = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        return esquema + "://" + uri.getHost().toLowerCase() + puerto + ruta;
    }

    private static boolean esLocal(String url) {
        String host = URI.create(url).getHost();
        return host.equals("localhost") || host.equals("127.0.0.1") || host.endsWith(".localhost");
    }
}

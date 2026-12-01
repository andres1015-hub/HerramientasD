package com.example.ProyectoDesarrollo.Config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Propaga un identificador de petición en la cabecera {@code X-Request-Id} y en
 * el MDC, de modo que todos los logs de una misma petición se puedan correlacionar.
 */
@Component
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String CABECERA = "X-Request-Id";
    public static final String MDC_CLAVE = "requestId";

    private static final Pattern VALIDA = Pattern.compile("^[A-Za-z0-9._-]{1,100}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String solicitado = request.getHeader(CABECERA);
        String requestId = solicitado != null && VALIDA.matcher(solicitado).matches()
                ? solicitado : UUID.randomUUID().toString();

        MDC.put(MDC_CLAVE, requestId);
        response.setHeader(CABECERA, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_CLAVE);
        }
    }
}

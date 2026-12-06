package com.example.ProyectoDesarrollo.Security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Corta el POST /login mientras el DNI o la IP estén bloqueados por demasiados fallos,
 * sin llegar a comprobar la contraseña. Se registra en SecurityConfig (no es @Component
 * para no duplicarse en la cadena de filtros del servidor).
 */
public class LimiteIntentosLoginFilter extends OncePerRequestFilter {

    private final IntentosLogin intentos;

    public LimiteIntentosLoginFilter(IntentosLogin intentos) {
        this.intentos = intentos;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equalsIgnoreCase(request.getMethod())
                && (request.getContextPath() + "/login").equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (intentos.bloqueado(request.getParameter("dni"), request.getRemoteAddr())) {
            response.sendRedirect(request.getContextPath() + "/login?bloqueado");
            return;
        }
        chain.doFilter(request, response);
    }
}

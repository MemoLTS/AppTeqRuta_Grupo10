package cl.teqruta.traslados.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Exige "Authorization: Bearer <token>" (propiedad teqruta.token). Con token vacio no exige nada. */
@Component
public class FiltroToken extends OncePerRequestFilter {

    private final String token;

    public FiltroToken(@Value("${teqruta.token:}") String token) {
        this.token = token;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        return token.isBlank() || ruta.equals("/api/v1/salud") || ruta.startsWith("/h2-console");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String enviado = request.getHeader("Authorization");
        byte[] esperado = ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
        if (enviado != null && MessageDigest.isEqual(esperado, enviado.getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"mensaje\":\"Token inválido o ausente\"}");
    }
}

package com.uade.tpo.marketplace.security;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.uade.tpo.marketplace.repository.UsuarioRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Filtro de autenticación basado en el header X-Usuario-Id utilizado por el Marketplace.
 * Puebla el SecurityContext con UsuarioDetailsImpl para que los endpoints protegidos
 * (usuarios, productos, carrito y órdenes) reciban el usuario autenticado correctamente.
 */
@Component
public class UsuarioHeaderAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER_USUARIO = "X-Usuario-Id";

    private final UsuarioRepository usuarioRepository;

    public UsuarioHeaderAuthenticationFilter(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String headerValor = request.getHeader(HEADER_USUARIO);

        if (headerValor != null && !headerValor.isBlank()
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Long usuarioId = Long.valueOf(headerValor.trim());
                usuarioRepository.findById(usuarioId).ifPresent(usuario -> {
                    UsuarioDetailsImpl details = new UsuarioDetailsImpl(usuario);
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                });
            } catch (NumberFormatException ignored) {
                // Header inválido: no se autentica la solicitud y Spring Security responderá 401 si la ruta lo requiere.
            }
        }

        filterChain.doFilter(request, response);
    }
}

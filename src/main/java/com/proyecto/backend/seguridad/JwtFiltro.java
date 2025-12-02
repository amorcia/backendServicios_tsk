package com.proyecto.backend.seguridad;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.backend.dtos.UsuarioApiDTO;
import com.proyecto.backend.servicios.ApiDatosCliente;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.Key;
import java.util.List;
import java.util.Map;

@Component
public class JwtFiltro extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final ApiDatosCliente apiDatosCliente;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtFiltro(JwtUtil jwtUtil, ApiDatosCliente apiDatosCliente) {
        this.jwtUtil = jwtUtil;
        this.apiDatosCliente = apiDatosCliente;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String token = null;
        String tokenSource = null;
        String requestURI = request.getRequestURI();

        // Log solo para rutas protegidas (no CSS/JS)
        boolean isStaticResource = requestURI.contains("/css/") || requestURI.contains("/js/") ||
                requestURI.contains("/images/") || requestURI.contains("/static/");

        if (!isStaticResource) {
            System.out.println("[JwtFiltro] Procesando request: " + requestURI);
        }

        // 1. Intentar obtener del header Authorization
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7);
            tokenSource = "Header Authorization";
        }

        // 2. Si no está en header, intentar obtener de la sesión
        if (token == null) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                token = (String) session.getAttribute("token");
                if (token != null) {
                    tokenSource = "Sesión HTTP";
                }
            }
        }

        // 3. Si no está en sesión, intentar obtener de cookie
        if (token == null && request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if ("jwt_token".equals(c.getName())) {
                    token = c.getValue();
                    tokenSource = "Cookie jwt_token";
                    break;
                }
            }
        }

        if (token != null && !isStaticResource) {
            System.out.println("[JwtFiltro] Token encontrado en: " + tokenSource);

            try {
                // Decodificar el payload para extraer el email
                String[] partes = token.split("\\.");
                if (partes.length < 2) {
                    throw new RuntimeException("Token mal formado (partes insuficientes)");
                }

                String payloadBase64 = partes[1];
                byte[] decoded = java.util.Base64.getUrlDecoder().decode(payloadBase64);
                Map<String, Object> payload = objectMapper.readValue(decoded, Map.class);

                String email = (String) payload.get("email");
                if (email == null || email.isBlank()) {
                    throw new RuntimeException("Token sin email válido");
                }

                System.out.println("[JwtFiltro] Email extraído del token: " + email);

                // Obtener usuario de la API para conseguir su tokenSecret
                UsuarioApiDTO usuarioApi = apiDatosCliente.obtenerUsuarioPorEmail(email);
                if (usuarioApi == null) {
                    System.err.println("[JwtFiltro] ERROR: Usuario no encontrado en API de datos: " + email);
                    throw new RuntimeException("Usuario no encontrado en API de datos");
                }

                if (usuarioApi.getTokenSecret() == null || usuarioApi.getTokenSecret().isBlank()) {
                    System.err.println("[JwtFiltro] ERROR CRÍTICO: tokenSecret es NULL o vacío para usuario: " + email);
                    System.err.println("[JwtFiltro] El usuario debe hacer login de nuevo para generar tokenSecret");
                    throw new RuntimeException("No se encontró tokenSecret para el usuario");
                }

                System.out.println("[JwtFiltro] tokenSecret encontrado (primeros 10 chars): " +
                        usuarioApi.getTokenSecret().substring(0, Math.min(10, usuarioApi.getTokenSecret().length()))
                        + "...");

                // Validar el token con la clave personal del usuario
                Key clave = Keys
                        .hmacShaKeyFor(usuarioApi.getTokenSecret().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Claims claims = jwtUtil.obtenerClaimsConClave(token, clave);

                String rol = claims.get("rol", String.class);
                if (rol == null || rol.isBlank()) {
                    rol = "User";
                }
                rol = rol.trim();

                // Usar el rol tal cual viene del JWT (Admin, Owner, User)
                SimpleGrantedAuthority autoridad = new SimpleGrantedAuthority(rol);

                System.out.println(
                        "[JwtFiltro] ✓ Autenticación exitosa - Usuario: " + email + " | Rol: " + rol);

                Authentication auth = new UsernamePasswordAuthenticationToken(email, null, List.of(autoridad));
                SecurityContextHolder.getContext().setAuthentication(auth);

            } catch (Exception ex) {
                System.err.println("[JwtFiltro] ✗ Error validando token: " + ex.getMessage());
                ex.printStackTrace();
                SecurityContextHolder.clearContext();
            }
        } else if (!isStaticResource && token == null) {
            System.out.println("[JwtFiltro] No se encontró token (ni en header, ni sesión, ni cookie)");
        }

        filterChain.doFilter(request, response);
    }
}

package com.proyecto.backend.seguridad;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;

@Component
public class JwtUtil {

    private final long expiracionMs;

    public JwtUtil(@Value("${jwt.expiracionMs}") long expiracionMs) {
        this.expiracionMs = expiracionMs;
    }

    public String generarTokenConClavePersonal(Integer id, String email, String rol, String clavePersonal) {
        Key clave = Keys.hmacShaKeyFor(clavePersonal.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + expiracionMs);

        return Jwts.builder()
                .claim("id", id)
                .claim("email", email)
                .claim("rol", rol)
                .setIssuedAt(ahora)
                .setExpiration(expiracion)
                .signWith(clave, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims obtenerClaimsConClave(String token, Key clave) {
        return Jwts.parserBuilder().setSigningKey(clave).build().parseClaimsJws(token).getBody();
    }
}

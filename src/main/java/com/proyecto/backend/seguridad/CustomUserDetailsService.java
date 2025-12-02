package com.proyecto.backend.seguridad;

import com.proyecto.backend.dtos.UsuarioApiDTO;
import com.proyecto.backend.servicios.ApiDatosCliente;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final ApiDatosCliente apiDatosCliente;

    public CustomUserDetailsService(ApiDatosCliente apiDatosCliente) {
        this.apiDatosCliente = apiDatosCliente;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // Buscamos el usuario en la API externa
        UsuarioApiDTO usuarioDTO = apiDatosCliente.obtenerUsuarioPorEmail(email);

        if (usuarioDTO == null) {
            throw new UsernameNotFoundException("Usuario no encontrado con email: " + email);
        }

        // Convertimos el rol (String) a GrantedAuthority
        // Asumimos que rolNombre viene como "ADMIN", "USER", etc.
        // Spring Security suele usar prefijo "ROLE_"
        String rol = usuarioDTO.getRolNombre();
        if (rol == null) {
            rol = "USER"; // Rol por defecto si viene null
        }
        if (!rol.startsWith("ROLE_")) {
            rol = "ROLE_" + rol.toUpperCase();
        }

        List<GrantedAuthority> authorities = Collections.singletonList(new SimpleGrantedAuthority(rol));

        // Retornamos el objeto User de Spring Security
        // Importante: usuarioDTO.getPassword() debe ser el hash BCrypt si la API
        // devuelve el hash.
        // Si la API devuelve texto plano (mala práctica), habría que ver cómo
        // manejarlo,
        // pero asumiremos que devuelve el hash almacenado.
        return new User(
                usuarioDTO.getEmail(),
                usuarioDTO.getPassword(),
                Boolean.TRUE.equals(usuarioDTO.getActivo()), // enabled
                true, // accountNonExpired
                true, // credentialsNonExpired
                true, // accountNonLocked
                authorities);
    }
}

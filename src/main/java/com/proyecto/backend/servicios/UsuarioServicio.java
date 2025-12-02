package com.proyecto.backend.servicios;

import com.proyecto.backend.dtos.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UsuarioServicio {

    private final ApiDatosCliente apiDatosCliente;
    private final PasswordEncoder passwordEncoder;

    public UsuarioServicio(ApiDatosCliente apiDatosCliente, PasswordEncoder passwordEncoder) {
        this.apiDatosCliente = apiDatosCliente;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UsuarioRespuestaDTO> listarUsuarios() {
        List<UsuarioApiDTO> lista = apiDatosCliente.listarUsuarios();
        return lista.stream().map(this::mapearARespuesta).collect(Collectors.toList());
    }

    public UsuarioRespuestaDTO obtenerPorId(String email) {
        UsuarioApiDTO apiDto = apiDatosCliente.obtenerUsuarioPorEmail(email);
        return mapearARespuesta(apiDto);
    }

    public UsuarioRespuestaDTO actualizarUsuario(String email, UsuarioActualizarDTO actualizarDTO) {
        if (actualizarDTO.getPassword() != null && !actualizarDTO.getPassword().isEmpty()) {
            actualizarDTO.setPassword(passwordEncoder.encode(actualizarDTO.getPassword()));
        }
        UsuarioApiDTO apiDto = apiDatosCliente.actualizarUsuarioPorEmail(email, actualizarDTO);
        return mapearARespuesta(apiDto);
    }

    public UsuarioRespuestaDTO crearUsuario(UsuarioActualizarDTO nuevoUsuario) {
        if (nuevoUsuario.getPassword() != null && !nuevoUsuario.getPassword().isEmpty()) {
            nuevoUsuario.setPassword(passwordEncoder.encode(nuevoUsuario.getPassword()));
        }
        UsuarioApiDTO apiDto = apiDatosCliente.crearUsuario(nuevoUsuario);
        return mapearARespuesta(apiDto);
    }

    private UsuarioRespuestaDTO mapearARespuesta(UsuarioApiDTO apiDto) {
        if (apiDto == null)
            return null;
        UsuarioRespuestaDTO dto = new UsuarioRespuestaDTO();
        dto.setId(apiDto.getId());
        dto.setNombre(apiDto.getNombre());
        dto.setEmail(apiDto.getEmail());
        dto.setRol(apiDto.getRolNombre());
        dto.setActivo(apiDto.getActivo());
        return dto;
    }
}

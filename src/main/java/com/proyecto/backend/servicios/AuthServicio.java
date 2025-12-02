package com.proyecto.backend.servicios;

import com.proyecto.backend.dtos.*;
import com.proyecto.backend.seguridad.JwtUtil;
import com.proyecto.backend.utilidades.PasswordUtil;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuthServicio {

    private final ApiDatosCliente apiDatosCliente;
    private final PasswordUtil passwordUtil;
    private final JwtUtil jwtUtil;
    private final EmailServicio emailServicio;

    private final long DURACION_MINUTOS_CODIGO = 15;

    public AuthServicio(ApiDatosCliente apiDatosCliente,
            PasswordUtil passwordUtil,
            JwtUtil jwtUtil,
            EmailServicio emailServicio) {
        this.apiDatosCliente = apiDatosCliente;
        this.passwordUtil = passwordUtil;
        this.jwtUtil = jwtUtil;
        this.emailServicio = emailServicio;
    }

    public LoginRespuestaDTO autenticar(String email, String password) {
        UsuarioApiDTO usuario = null;
        try {
            usuario = apiDatosCliente.obtenerUsuarioPorEmail(email);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (usuario == null) {
            throw new RuntimeException("Usuario no encontrado");
        }
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new RuntimeException("Usuario inactivo");
        }

        boolean coincide = passwordUtil.matches(password, usuario.getPassword());
        if (!coincide)
            throw new RuntimeException("Credenciales inválidas");

        // generar tokenSecret si no existe
        if (usuario.getTokenSecret() == null || usuario.getTokenSecret().isBlank()) {
            System.out.println("[AuthServicio] Usuario " + email + " no tiene tokenSecret. Generando uno nuevo...");
            String nuevaClave = generarClaveUnica();
            UsuarioActualizarDTO act = new UsuarioActualizarDTO();
            act.setTokenSecret(nuevaClave);

            try {
                apiDatosCliente.actualizarUsuarioPorEmail(email, act);
                System.out.println("[AuthServicio] tokenSecret actualizado en API de datos");

                // Recargar usuario para confirmar que se guardó
                usuario = apiDatosCliente.obtenerUsuarioPorEmail(email);

                if (usuario.getTokenSecret() == null || usuario.getTokenSecret().isBlank()) {
                    System.err.println("[AuthServicio] ERROR CRÍTICO: tokenSecret sigue NULL después de actualizar");
                    throw new RuntimeException("No se pudo guardar tokenSecret en la base de datos");
                }

                System.out.println("[AuthServicio] ✓ tokenSecret confirmado en BD");
            } catch (Exception e) {
                System.err.println("[AuthServicio] ERROR al actualizar tokenSecret: " + e.getMessage());
                e.printStackTrace();
                throw new RuntimeException("Error al generar clave de seguridad del usuario");
            }
        }

        boolean primerLogin = "tsk006".equals(password);

        String token = jwtUtil.generarTokenConClavePersonal(
                usuario.getId(), usuario.getEmail(), usuario.getRolNombre(), usuario.getTokenSecret());

        UsuarioRespuestaDTO usuarioResp = new UsuarioRespuestaDTO();
        usuarioResp.setId(usuario.getId());
        usuarioResp.setNombre(usuario.getNombre());
        usuarioResp.setEmail(usuario.getEmail());
        usuarioResp.setRol(usuario.getRolNombre());
        usuarioResp.setActivo(usuario.getActivo());

        return new LoginRespuestaDTO(token, usuarioResp, primerLogin);
    }

    public void generarYEnviarCodigoRecuperacion(String email) {
        UsuarioApiDTO usuario = apiDatosCliente.obtenerUsuarioPorEmail(email);
        if (usuario == null)
            throw new RuntimeException("Usuario no encontrado");

        String codigo = generarCodigoSeisDigitos();
        LocalDateTime expiracion = LocalDateTime.now().plusMinutes(DURACION_MINUTOS_CODIGO);

        UsuarioActualizarDTO actualizar = new UsuarioActualizarDTO();
        actualizar.setCodigoRecuperacion(codigo);
        actualizar.setFechaExpiracionCodigo(expiracion);

        apiDatosCliente.actualizarUsuarioPorEmail(email, actualizar);

        String asunto = "Código de Recuperación - TaskFlow Solutions";
        String cuerpo = crearEmailRecuperacion(codigo);
        emailServicio.enviarEmail(email, asunto, cuerpo);
    }

    private String crearEmailRecuperacion(String codigo) {
        return "<!DOCTYPE html>" +
                "<html>" +
                "<head><meta charset='UTF-8'></head>" +
                "<body style='font-family: Arial, sans-serif; background-color: #f4f4f4; padding: 20px;'>" +
                "<div style='max-width: 600px; margin: 0 auto; background-color: white; border-radius: 10px; overflow: hidden; box-shadow: 0 2px 10px rgba(0,0,0,0.1);'>"
                +
                "<div style='background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); padding: 30px; text-align: center;'>"
                +
                "<h1 style='color: white; margin: 0; font-size: 28px;'>☑️ TaskFlow Solutions</h1>" +
                "</div>" +
                "<div style='padding: 40px 30px;'>" +
                "<h2 style='color: #333; margin-top: 0;'>Recuperación de Contraseña</h2>" +
                "<p style='color: #666; font-size: 16px; line-height: 1.6;'>Hemos recibido una solicitud para restablecer tu contraseña. Utiliza el siguiente código de verificación:</p>"
                +
                "<div style='background-color: #f8f9fa; border-left: 4px solid #667eea; padding: 20px; margin: 30px 0; text-align: center;'>"
                +
                "<div style='font-size: 32px; font-weight: bold; color: #667eea; letter-spacing: 8px; font-family: monospace;'>"
                + codigo + "</div>" +
                "</div>" +
                "<p style='color: #666; font-size: 14px; line-height: 1.6;'><strong>Este código expirará en 15 minutos.</strong></p>"
                +
                "<p style='color: #666; font-size: 14px; line-height: 1.6;'>Si no solicitaste este cambio, puedes ignorar este correo de forma segura.</p>"
                +
                "<hr style='border: none; border-top: 1px solid #eee; margin: 30px 0;'>" +
                "<p style='color: #999; font-size: 12px; text-align: center;'>TaskFlow Solutions - Sistema de Gestión de Proyectos</p>"
                +
                "</div>" +
                "</div>" +
                "</body>" +
                "</html>";
    }

    public boolean verificarCodigoRecuperacion(String email, String codigo) {
        UsuarioApiDTO usuario = apiDatosCliente.obtenerUsuarioPorEmail(email);
        if (usuario == null)
            throw new RuntimeException("Usuario no encontrado");

        if (usuario.getCodigoRecuperacion() == null)
            return false;

        // Limpiar espacios y comparar
        String codigoGuardado = usuario.getCodigoRecuperacion().trim();
        String codigoIngresado = codigo.trim();

        System.out.println("[DEBUG] Código guardado: '" + codigoGuardado + "'");
        System.out.println("[DEBUG] Código ingresado: '" + codigoIngresado + "'");

        if (!codigoGuardado.equals(codigoIngresado))
            return false;
        if (usuario.getFechaExpiracionCodigo() == null)
            return false;
        if (usuario.getFechaExpiracionCodigo().isBefore(LocalDateTime.now()))
            return false;

        // limpiar codigo
        UsuarioActualizarDTO limpiar = new UsuarioActualizarDTO();
        limpiar.setCodigoRecuperacion(null);
        limpiar.setFechaExpiracionCodigo(null);
        apiDatosCliente.actualizarUsuarioPorEmail(email, limpiar);
        return true;
    }

    public void cambiarPassword(String email, String nuevaPasswordTextoClaro) {
        UsuarioApiDTO usuario = apiDatosCliente.obtenerUsuarioPorEmail(email);
        if (usuario == null)
            throw new RuntimeException("Usuario no encontrado");

        String hashed = passwordUtil.hash(nuevaPasswordTextoClaro);
        UsuarioActualizarDTO actualizar = new UsuarioActualizarDTO();
        actualizar.setPassword(hashed);
        apiDatosCliente.actualizarUsuarioPorEmail(email, actualizar);
    }

    private String generarClaveUnica() {
        return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    private String generarCodigoSeisDigitos() {
        int n = (int) (Math.random() * 900000) + 100000;
        return String.valueOf(n);
    }
}

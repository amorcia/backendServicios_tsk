package com.proyecto.backend.controladores;

import com.proyecto.backend.dtos.*;
import com.proyecto.backend.servicios.AuthServicio;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/auth")
public class AuthControlador {

    private final AuthServicio authServicio;

    public AuthControlador(AuthServicio authServicio) {
        this.authServicio = authServicio;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "vistas/Login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password, HttpSession session, Model model,
            jakarta.servlet.http.HttpServletResponse response) {
        try {
            LoginRespuestaDTO res = authServicio.autenticar(email, password);

            // Crear cookie con el token
            jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("jwt_token", res.getToken());
            cookie.setHttpOnly(true);
            cookie.setPath("/");
            cookie.setMaxAge(24 * 60 * 60); // 1 día
            response.addCookie(cookie);

            session.setAttribute("token", res.getToken());
            session.setAttribute("usuario", res.getUsuario());

            // Si requiere reset, marcar en sesión y redirigir
            if (res.isRequiresReset()) {
                session.setAttribute("FORCE_RESET", true);
                return "redirect:/auth/force-change-password";
            } else {
                session.removeAttribute("FORCE_RESET");
            }

            return "redirect:/menu";
        } catch (Exception ex) {
            model.addAttribute("error",
                    "Las credenciales ingresadas son incorrectas. Por favor, verifique su email y contraseña.");
            return "vistas/Login";
        }
    }

    @GetMapping("/force-change-password")
    public String forceChangePasswordPage() {
        return "vistas/CambioContraseña";
    }

    @PostMapping("/force-change-password")
    public String processForceChangePassword(@RequestParam String newPassword, @RequestParam String confirmPassword,
            HttpSession session, Model model) {
        UsuarioRespuestaDTO usuario = (UsuarioRespuestaDTO) session.getAttribute("usuario");
        if (usuario == null)
            return "redirect:/auth/login";

        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("error", "Las contraseñas no coinciden");
            return "vistas/CambioContraseña";
        }

        try {
            authServicio.cambiarPassword(usuario.getEmail(), newPassword);
            session.removeAttribute("FORCE_RESET");
            return "redirect:/menu";
        } catch (Exception ex) {
            model.addAttribute("error",
                    "No se pudo cambiar la contraseña. Por favor, verifique que ambas contraseñas coincidan.");
            return "vistas/CambioContraseña";
        }
    }

    @GetMapping("/olvidar")
    public String olvidarPage() {
        return "vistas/RecuperarEmail";
    }

    @PostMapping("/olvidar")
    public String olvidar(@RequestParam String email, Model model) {
        try {
            authServicio.generarYEnviarCodigoRecuperacion(email);
            return "redirect:/auth/verificar-codigo?email=" + email;
        } catch (Exception ex) {
            model.addAttribute("error",
                    "No se pudo enviar el código de recuperación. Por favor, verifique que el email sea correcto.");
            return "vistas/RecuperarEmail";
        }
    }

    @GetMapping("/verificar-codigo")
    public String verificarCodigoPage(@RequestParam String email, Model model) {
        model.addAttribute("email", email);
        return "vistas/RecuperarCodigo";
    }

    @PostMapping("/verificar-codigo")
    public String verificarCodigo(@RequestParam String email, @RequestParam String codigo, Model model) {
        try {
            boolean ok = authServicio.verificarCodigoRecuperacion(email, codigo);
            if (ok) {
                return "redirect:/auth/reset-password?email=" + email + "&codigo=" + codigo;
            } else {
                model.addAttribute("error", "Código incorrecto");
                model.addAttribute("email", email);
                return "vistas/RecuperarCodigo";
            }
        } catch (Exception ex) {
            model.addAttribute("error",
                    "El código ingresado es incorrecto o ha expirado. Por favor, inténtelo de nuevo.");
            model.addAttribute("email", email);
            return "vistas/RecuperarCodigo";
        }
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage(@RequestParam String email, @RequestParam String codigo, Model model) {
        model.addAttribute("email", email);
        model.addAttribute("codigo", codigo);
        return "vistas/RecuperarReset";
    }

    @PostMapping("/reset-password")
    public String processResetPassword(@RequestParam String email, @RequestParam String codigo,
            @RequestParam String newPassword, @RequestParam String confirmPassword, Model model) {

        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("error", "Las contraseñas no coinciden");
            model.addAttribute("email", email);
            model.addAttribute("codigo", codigo);
            return "vistas/RecuperarReset";
        }

        try {
            // Verificar código nuevamente por seguridad antes de cambiar
            boolean ok = authServicio.verificarCodigoRecuperacion(email, codigo);
            if (!ok) {
                model.addAttribute("error", "El código es inválido o ha expirado");
                model.addAttribute("email", email);
                return "vistas/RecuperarCodigo";
            }

            authServicio.cambiarPassword(email, newPassword);
            return "redirect:/auth/login?resetSuccess";
        } catch (Exception ex) {
            model.addAttribute("error",
                    "No se pudo restablecer la contraseña. Por favor, inténtelo de nuevo más tarde.");
            model.addAttribute("email", email);
            model.addAttribute("codigo", codigo);
            return "vistas/RecuperarReset";
        }
    }

}

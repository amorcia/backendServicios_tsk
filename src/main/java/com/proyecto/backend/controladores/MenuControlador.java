package com.proyecto.backend.controladores;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MenuControlador {

    @GetMapping("/menu")
    public String menu(org.springframework.ui.Model model) {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        String role = "";
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            role = auth.getAuthorities().stream()
                    .findFirst()
                    .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                    .orElse("");
        }
        System.out.println("[MenuControlador] Usuario: " + (auth != null ? auth.getName() : "null") + ", Rol: " + role);
        model.addAttribute("currentUserRole", role);
        return "vistas/MenuSeleccion";
    }
}

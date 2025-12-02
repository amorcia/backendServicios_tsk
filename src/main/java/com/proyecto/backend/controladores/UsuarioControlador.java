package com.proyecto.backend.controladores;

import com.proyecto.backend.dtos.UsuarioActualizarDTO;
import com.proyecto.backend.dtos.UsuarioApiDTO;
import com.proyecto.backend.servicios.ApiDatosCliente;
import com.proyecto.backend.servicios.AuthServicio;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/usuarios")
public class UsuarioControlador {

    private final AuthServicio authServicio;
    private final ApiDatosCliente apiDatosCliente;

    public UsuarioControlador(AuthServicio authServicio, ApiDatosCliente apiDatosCliente) {
        this.authServicio = authServicio;
        this.apiDatosCliente = apiDatosCliente;
    }

    @GetMapping
    public String listar(Model model) {
        try {
            System.out.println("[UsuarioControlador] Accediendo a /usuarios");

            // Obtener usuario actual para evitar errores de SpEL en Thymeleaf
            org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                    .getContext().getAuthentication();
            String role = "";
            if (auth != null) {
                model.addAttribute("currentEmail", auth.getName());
                role = auth.getAuthorities().stream()
                        .findFirst()
                        .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                        .orElse("");
                model.addAttribute("currentUserRole", role);
                System.out.println("[UsuarioControlador] Usuario actual: " + auth.getName() + ", Rol: " + role);
            }

            // Seguridad: Solo Admin y Owner pueden acceder
            System.out.println("[UsuarioControlador] DEBUG: Rol detectado: '" + role + "'");

            if (!role.equalsIgnoreCase("Admin") && !role.equalsIgnoreCase("Owner")) {
                System.out.println("[UsuarioControlador] Acceso denegado para rol: " + role);
                return "redirect:/menu";
            }

            List<?> usuarios = apiDatosCliente.listarUsuarios();
            System.out.println(
                    "[UsuarioControlador] Usuarios recuperados: " + (usuarios != null ? usuarios.size() : "null"));
            model.addAttribute("usuarios", usuarios);
            model.addAttribute("nuevoUsuario", new UsuarioActualizarDTO());
            return "vistas/GestionUsuarios";
        } catch (Exception ex) {
            System.out.println("[UsuarioControlador] Error: " + ex.getMessage());
            ex.printStackTrace();
            model.addAttribute("error",
                    "Ha ocurrido un error al cargar los usuarios. Por favor, inténtelo de nuevo más tarde.");
            model.addAttribute("usuarios", List.of());
            model.addAttribute("nuevoUsuario", new UsuarioActualizarDTO());
            return "vistas/GestionUsuarios";
        }
    }

    @PostMapping
    public String crear(@ModelAttribute UsuarioActualizarDTO dto, @RequestParam(required = false) String rol,
            Model model) {
        try {
            // Asignar contraseña por defecto
            dto.setPassword("tsk006");
            // Mapear nombre de rol a ID
            if (rol != null) {
                dto.setRolId(mapRolToId(rol));
            } else {
                dto.setRolId(7); // Default Colaborador
            }

            apiDatosCliente.crearUsuario(dto);
            return "redirect:/usuarios";
        } catch (Exception ex) {
            model.addAttribute("error",
                    "No se pudo crear el usuario. Por favor, verifique los datos e inténtelo de nuevo.");
            return listar(model);
        }
    }

    @PostMapping("/actualizar")
    public String actualizar(@RequestParam String emailOriginal, @ModelAttribute UsuarioActualizarDTO dto,
            @RequestParam(required = false) String rol, Model model, Authentication auth) {
        try {
            String currentEmail = auth.getName();
            Object currentUserObj = apiDatosCliente.obtenerUsuarioPorEmail(currentEmail);
            if (currentUserObj == null)
                return "redirect:/usuarios";

            UsuarioApiDTO currentUser = (UsuarioApiDTO) currentUserObj;
            Integer currentRolId = currentUser.getRolId();

            Object targetUserObj = apiDatosCliente.obtenerUsuarioPorEmail(emailOriginal);
            if (targetUserObj == null)
                return "redirect:/usuarios";

            UsuarioApiDTO targetUser = (UsuarioApiDTO) targetUserObj;
            Integer targetRolId = targetUser.getRolId();

            boolean puedeEditar = false;

            if (currentRolId != null) {
                if (currentRolId == 1) { // Owner
                    // Owner puede editar a todos (incluido sí mismo)
                    puedeEditar = true;
                } else if (currentRolId == 2) { // Admin
                    // Admin puede editarse a sí mismo
                    if (currentEmail.equals(emailOriginal)) {
                        puedeEditar = true;
                    }
                    // Admin puede editar a inferiores (> 2)
                    else if (targetRolId != null && targetRolId > 2) {
                        puedeEditar = true;
                    }
                }
            }

            if (!puedeEditar) {
                System.err.println("[SEGURIDAD] Usuario " + currentEmail + " intentó editar a " + emailOriginal
                        + " sin permisos.");
                return "redirect:/usuarios";
            }

            if (rol != null) {
                dto.setRolId(mapRolToId(rol));
            }
            apiDatosCliente.actualizarUsuarioPorEmail(emailOriginal, dto);
            return "redirect:/usuarios";
        } catch (Exception ex) {
            model.addAttribute("error", "No se pudo actualizar el usuario. Por favor, inténtelo de nuevo más tarde.");
            return listar(model);
        }
    }

    @PostMapping("/eliminar")
    public String eliminar(@RequestParam("emails") List<String> emails, Authentication auth, Model model) {
        try {
            String currentEmail = auth.getName();
            Object currentUserObj = apiDatosCliente.obtenerUsuarioPorEmail(currentEmail);
            if (currentUserObj == null)
                return "redirect:/usuarios";

            UsuarioApiDTO currentUser = (UsuarioApiDTO) currentUserObj;
            Integer currentRolId = currentUser.getRolId();

            for (String email : emails) {
                // 1. Evitar borrarse a sí mismo
                if (currentEmail.equals(email)) {
                    continue;
                }

                // 2. Obtener usuario objetivo
                Object targetUserObj = apiDatosCliente.obtenerUsuarioPorEmail(email);
                if (targetUserObj == null)
                    continue;

                UsuarioApiDTO targetUser = (UsuarioApiDTO) targetUserObj;
                Integer targetRolId = targetUser.getRolId();

                // 3. Lógica de permisos estricta
                boolean puedeEliminar = false;

                if (currentRolId != null) {
                    if (currentRolId == 1) { // Owner
                        // Puede borrar a cualquiera MENOS a otros Owners (1)
                        if (targetRolId != 1) {
                            puedeEliminar = true;
                        }
                    } else if (currentRolId == 2) { // Admin
                        // Puede borrar a cualquiera que NO sea Admin (2) ni Owner (1)
                        // Es decir, roles > 2 (Jefe Proyecto, Product Owner, etc.)
                        if (targetRolId != null && targetRolId > 2) {
                            puedeEliminar = true;
                        }
                    }
                }

                if (puedeEliminar) {
                    apiDatosCliente.eliminarUsuarioPorEmail(email);
                } else {
                    System.err.println("[SEGURIDAD] Usuario " + currentEmail + " (Rol " + currentRolId +
                            ") intentó eliminar a " + email + " (Rol " + targetRolId + ") sin permisos.");
                }
            }
            return "redirect:/usuarios";
        } catch (Exception ex) {
            model.addAttribute("error", "No se pudo eliminar el usuario. Por favor, inténtelo de nuevo más tarde.");
            return listar(model);
        }
    }

    @PostMapping("/cambiar-password")
    public String cambiarPassword(@RequestParam String email, @RequestParam String nuevaPassword,
            @RequestParam(required = false) String codigo, Model model) {
        try {
            if (codigo != null && !codigo.isBlank()) {
                boolean ok = authServicio.verificarCodigoRecuperacion(email, codigo);
                if (!ok) {
                    model.addAttribute("error", "El código de verificación es inválido o ha expirado.");
                    model.addAttribute("email", email);
                    model.addAttribute("codigo", codigo);
                    return "vistas/RecuperarReset";
                }
            }
            authServicio.cambiarPassword(email, nuevaPassword);
            return "redirect:/auth/login?reset=success";
        } catch (Exception ex) {
            model.addAttribute("error", "No se pudo cambiar la contraseña. Por favor, inténtelo de nuevo más tarde.");
            model.addAttribute("email", email);
            model.addAttribute("codigo", codigo);
            return "vistas/RecuperarReset";
        }
    }

    private Integer mapRolToId(String rolNombre) {
        if (rolNombre == null)
            return 7;
        switch (rolNombre) {
            case "Owner":
                return 1;
            case "Admin":
                return 2;
            case "Jefe de Proyecto":
                return 3;
            case "Product Owner":
                return 4;
            case "Scrum Master":
                return 5;
            case "DV":
                return 6;
            case "Colaborador":
                return 7;
            default:
                return 7;
        }
    }
}

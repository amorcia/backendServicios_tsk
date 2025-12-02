package com.proyecto.backend.seguridad;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Configuración de seguridad principal.
 * Usa controlador personalizado para autenticación en lugar de Spring Security
 * form login.
 */
@Configuration
public class SeguridadConfig {

        private final ForceResetFilter forceResetFilter;
        private final JwtFiltro jwtFiltro;

        public SeguridadConfig(ForceResetFilter forceResetFilter, JwtFiltro jwtFiltro) {
                this.forceResetFilter = forceResetFilter;
                this.jwtFiltro = jwtFiltro;
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

                http
                                .csrf(csrf -> csrf.disable())
                                .authorizeHttpRequests(auth -> auth
                                                // Permitir explícitamente login y endpoints públicos
                                                .requestMatchers("/auth/**").permitAll()
                                                // Recursos estáticos
                                                .requestMatchers("/css/**", "/js/**",
                                                                "/images/**", "/static/**")
                                                .permitAll()
                                                // Cualquier otra petición solo necesita autenticación (no verificamos
                                                // rol aquí)
                                                .anyRequest().authenticated())
                                .logout(logout -> logout
                                                .logoutUrl("/logout")
                                                .logoutSuccessUrl("/auth/login?logout")
                                                .permitAll())
                                .exceptionHandling(ex -> ex
                                                .accessDeniedHandler(accessDeniedHandler()))
                                // Disable default form login - we use custom controller
                                .formLogin(form -> form.disable());

                // Añadir filtro personalizado
                http.addFilterBefore(jwtFiltro, UsernamePasswordAuthenticationFilter.class);
                http.addFilterBefore(forceResetFilter, UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        @Bean
        public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
                return authConfig.getAuthenticationManager();
        }

        // Manejador personalizado para evitar la página blanca de 403
        @Bean
        public AccessDeniedHandler accessDeniedHandler() {
                return (request, response, accessDeniedException) -> {
                        // Redirigir al menú o a una página amigable en lugar de mostrar error
                        response.sendRedirect(request.getContextPath() + "/menu?error=access_denied");
                };
        }
}

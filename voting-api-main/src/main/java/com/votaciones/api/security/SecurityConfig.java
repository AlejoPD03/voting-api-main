package com.votaciones.api.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"error\": \"No autorizado. Envia un token Bearer valido.\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json");
                            response.getWriter()
                                    .write("{\"error\": \"Acceso denegado. No tienes permisos para esta accion.\"}");
                        }))
                .authorizeHttpRequests(auth -> auth
                        // Permite despachos asincronos de Spring MVC (necesario para SseEmitter en
                        // tiempo real)
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()

                        // Rutas publicas (login, registro, manejo de errores y OpenAPI)
                        .requestMatchers("/auth/**", "/error", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
                        .permitAll()

                        // Consultas publicas para transparencia electoral
                        .requestMatchers(HttpMethod.GET, "/elections/**", "/parties/**", "/candidates/**",
                                "/votes/statistics")
                        .permitAll()

                        // Solo votantes autenticados pueden emitir su voto
                        .requestMatchers(HttpMethod.POST, "/votes").hasRole("VOTER")

                        // Administracion del sistema, prorrogas en tiempo real y auditoria (solo ADMIN)
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/voters/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/votes").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/elections/**", "/parties/**", "/candidates/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/elections/**", "/parties/**", "/candidates/**")
                        .hasRole("ADMIN")

                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
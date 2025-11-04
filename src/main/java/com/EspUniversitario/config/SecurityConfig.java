package com.EspUniversitario.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // ✅ Permitir todas as origens (apenas para desenvolvimento)
        configuration.setAllowedOriginPatterns(Arrays.asList("*"));

        // ✅ Permitir métodos HTTP específicos
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        // ✅ Permitir todos os headers
        configuration.setAllowedHeaders(Arrays.asList("*"));

        // ✅ Permitir credenciais
        configuration.setAllowCredentials(true);

        // ✅ Expor headers de resposta (importante para APIs)
        configuration.setExposedHeaders(Arrays.asList("*"));

        // ✅ Cache do preflight por 1 hora
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // ✅ Habilitar CORS primeiro
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // ✅ Desabilitar CSRF para APIs REST
                .csrf(csrf -> csrf.disable())

                // ✅ Configurar autorização
                .authorizeHttpRequests(authz -> authz
                        .requestMatchers("/usuarios/login", "/usuarios/register").permitAll()
                        .requestMatchers("/usuarios/**").permitAll()
                        .requestMatchers("/produtos/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/**").permitAll() // Para health checks
                        .anyRequest().authenticated()
                )

                // ✅ Desabilitar autenticações desnecessárias
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable());

        return http.build();
    }
}
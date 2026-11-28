package cl.municipalidad.usuarios.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import cl.municipalidad.usuarios.filter.JwtAuthFilter;
import lombok.RequiredArgsConstructor;

@EnableWebSecurity
@EnableMethodSecurity
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {


    private final JwtAuthFilter jwtAuthFilter; 

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                "/v3/api-docs", 
                "/v3/api-docs/**", 
                "/swagger-ui/**",
                "/swagger-ui.html",
                "/api/v1/usuarios/doc/**",
                "/api/v1/usuarios/v3/api-docs",     
                "/api/v1/usuarios/v3/api-docs/**",  
                "/api/v1/usuarios/swagger-ui/**",
                "/api/v1/usuarios/swagger-ui.html"
            ).permitAll()

                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                
                .requestMatchers(HttpMethod.POST, "/api/v1/usuarios").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/usuarios/credenciales/solicitar",
                        "/api/v1/usuarios/credenciales/restablecer").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/noticias").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/buscar/email/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/buscar/rut/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/internal/buscar/email/**").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
            
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

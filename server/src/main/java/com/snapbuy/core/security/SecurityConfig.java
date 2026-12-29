package com.snapbuy.core.security;

import com.snapbuy.core.secure.PermissionCatalog;
import com.snapbuy.core.secure.utils.SecureUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, failure) ->
                        response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/**").access((authentication, context) -> {
                            var request = context.getRequest();
                            String path = request.getRequestURI().substring(request.getContextPath().length());
                            var code = PermissionCatalog.API.get(path);
                            return new org.springframework.security.authorization.AuthorizationDecision(
                                    code != null && SecureUtil.permitted(code) && SecureUtil.getUser().access().adminAccess());
                        })
                        .requestMatchers(PermissionCatalog.MEMBER_API.keySet().toArray(String[]::new)).access((authentication, context) -> {
                            var request = context.getRequest();
                            String path = request.getRequestURI().substring(request.getContextPath().length());
                            var code = PermissionCatalog.MEMBER_API.get(path);
                            return new org.springframework.security.authorization.AuthorizationDecision(
                                    code != null && SecureUtil.permitted(code) && SecureUtil.getUser().access().userAccess());
                        })
                        // 账号上下文和资料图片两端共用，具体图片的访问范围由服务层校验。
                        .requestMatchers("/api/auth/me", "/api/auth/context", "/api/auth/access-events",
                                "/api/user/profile/images").authenticated()
                        .requestMatchers("/api/user/**", "/api/market", "/api/market/**").access((authentication, context) -> {
                            var user = SecureUtil.getUser();
                            return new org.springframework.security.authorization.AuthorizationDecision(
                                    user != null && user.access() != null && user.access().userAccess());
                        })
                        .requestMatchers("/api/auth/login", "/api/auth/register", "/api/auth/verification-code",
                                "/api/auth/refresh", "/api/auth/logout", "/api/images", "/api/images/original",
                                "/api/products", "/api/products/storefront", "/api/products/detail").permitAll()
                        .requestMatchers("/api/**").denyAll()
                        .anyRequest().permitAll())
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
        config.setAllowedMethods(List.of("POST"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}

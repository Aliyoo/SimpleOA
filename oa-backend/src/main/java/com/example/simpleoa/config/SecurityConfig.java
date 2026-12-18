package com.example.simpleoa.config;

import com.example.simpleoa.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class    SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> extraAllowedOriginPatterns;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${cors.allowed-origin-patterns:}") List<String> extraAllowedOriginPatterns) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.extraAllowedOriginPatterns = extraAllowedOriginPatterns != null
                ? extraAllowedOriginPatterns
                : List.of();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(authz -> authz
                // 允许容器内部 ASYNC 二次分派（认证与权限已在初始 REQUEST 分派时完成校验）
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC).permitAll()
                // 明确允许公共访问端点
                .requestMatchers("/api/auth/login").permitAll()
                .requestMatchers("/api/auth/logout").permitAll()
                // 需要认证的API路径
                .requestMatchers("/api/auth/me").authenticated()
                .requestMatchers("/api/projects/**").authenticated()
                .requestMatchers("/api/worktime/**").authenticated()
                .requestMatchers("/api/users/**").authenticated()
                .requestMatchers("/api/tasks/**").authenticated()
                .requestMatchers("/api/departments/**").authenticated()
                .requestMatchers("/api/roles/**").authenticated()
                .requestMatchers("/api/dashboard/**").authenticated()
                .requestMatchers("/api/menu/**").authenticated()
                .requestMatchers("/api/leave/**").authenticated()
                .requestMatchers("/api/reimbursement/**").authenticated()
                .requestMatchers("/api/oa/**").authenticated()
                .requestMatchers("/api/approval/**").authenticated()
                .requestMatchers("/api/budget/**").authenticated()
                .requestMatchers("/api/performance/**").authenticated()
                        .requestMatchers("/api/files/**").authenticated()
                // 所有其他请求也需要认证
                .anyRequest().authenticated()
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        // 明确指定允许的域名（同时支持 HTTP 和 HTTPS）
        // 生产环境建议通过反向代理同源部署；如需额外放行域名或公网 IP，可通过环境变量 CORS_ALLOWED_ORIGINS 扩展
        List<String> allowedOriginPatterns = new ArrayList<>(Arrays.asList(
            "http://localhost:*",
            "https://localhost:*",
            "http://127.0.0.1:*",
            "https://127.0.0.1:*",
            "http://192.168.*.*:*",
            "https://192.168.*.*:*",
            "http://10.*.*.*:*",
            "https://10.*.*.*:*"
        ));
        for (String origin : extraAllowedOriginPatterns) {
            if (origin != null && !origin.isBlank() && !allowedOriginPatterns.contains(origin.trim())) {
                allowedOriginPatterns.add(origin.trim());
            }
        }
        configuration.setAllowedOriginPatterns(allowedOriginPatterns);
        
        // 允许的HTTP方法
        configuration.setAllowedMethods(Arrays.asList(
            "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD"
        ));
        
        // 允许的请求头
        configuration.setAllowedHeaders(Arrays.asList(
            "Authorization", 
            "Content-Type", 
            "X-Requested-With", 
            "Accept", 
            "Origin", 
            "Access-Control-Request-Method", 
            "Access-Control-Request-Headers",
            "Cache-Control"
        ));
        
        // 暴露的响应头
        configuration.setExposedHeaders(Arrays.asList(
            "Access-Control-Allow-Origin", 
            "Access-Control-Allow-Credentials",
            "Set-Cookie"
        ));
        
        // 允许发送Cookie
        configuration.setAllowCredentials(true);
        
        // 预检请求缓存时间（秒）
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

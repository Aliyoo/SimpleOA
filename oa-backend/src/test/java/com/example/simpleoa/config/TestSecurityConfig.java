package com.example.simpleoa.config;

import com.example.simpleoa.security.JwtAuthenticationFilter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 测试环境的安全配置
 * 
 * 用于替换生产环境的 SecurityConfig，避免 JwtAuthenticationFilter 的依赖问题。
 * 
 * 使用方式：
 * 1. 在 @WebMvcTest 测试中：@Import(TestSecurityConfig.class)
 * 2. 配合 @WithMockUser 注解模拟用户认证
 * 
 * 示例：
 * <pre>
 * {@code
 * @WebMvcTest(MyController.class)
 * @Import(TestSecurityConfig.class)
 * class MyControllerTest {
 *     
 *     @Test
 *     @WithMockUser(username = "admin", roles = {"ADMIN"})
 *     void testAdminAccess() throws Exception {
 *         // ...
 *     }
 * }
 * }
 * </pre>
 */
@TestConfiguration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class TestSecurityConfig {

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> disableMockJwtFilterRegistration(
            JwtAuthenticationFilter jwtAuthenticationFilter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(jwtAuthenticationFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    @Primary
    public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(authz -> authz
                // 公共端点
                .requestMatchers("/api/auth/login").permitAll()
                .requestMatchers("/api/auth/logout").permitAll()
                // 所有其他请求需要认证
                .anyRequest().authenticated()
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            );
        // 注意：不添加 JwtAuthenticationFilter，使用 Spring Security Test 的模拟认证

        return http.build();
    }
}

package com.example.simpleoa.config;

import com.example.simpleoa.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class    SecurityConfig {

    private static final String[] ADMIN_RESOURCE_PATHS = {
        "/api/roles", "/api/roles/**", "/api/permissions", "/api/permissions/**"
    };
    private static final String[] FINANCE_RESOURCE_PATHS = {
        "/api/payment", "/api/payment/**", "/api/collections", "/api/collections/**"
    };
    private static final String[] CONTRACT_WRITE_PATHS = {
        "/api/contracts", "/api/contracts/**", "/api/projects/*/contracts"
    };
    private static final String[] PROJECT_WRITE_PATHS = {
        "/api/projects", "/api/projects/*", "/api/projects/*/members/**",
        "/api/projects/*/tasks/**", "/api/projects/*/status"
    };
    private static final String[] BUDGET_WRITE_PATHS = {
        "/api/budgets", "/api/budgets/**"
    };
    private static final String[] OUTSOURCING_WRITE_PATHS = {
        "/api/outsourcing", "/api/outsourcing/**"
    };
    private static final String[] PERFORMANCE_WRITE_PATHS = {
        "/api/performance", "/api/performance/**"
    };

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
                // 允许容器内部 ASYNC/ERROR 二次分派（认证与权限已在初始 REQUEST 分派时完成校验）
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC, jakarta.servlet.DispatcherType.ERROR).permitAll()
                // 明确允许公共访问端点
                .requestMatchers("/api/auth/login").permitAll()
                .requestMatchers("/api/auth/logout").permitAll()

                // P0 安全止血：高风险管理与财务接口在后端强制角色控制
                // 用户、角色、权限、系统配置管理
                .requestMatchers(HttpMethod.POST, "/api/users", "/api/users/register").hasAnyRole("ADMIN", "HR_MANAGER", "HR")
                .requestMatchers(HttpMethod.PUT, "/api/users/**").hasAnyRole("ADMIN", "HR_MANAGER", "HR")
                .requestMatchers(HttpMethod.PATCH, "/api/users/**").hasAnyRole("ADMIN", "HR_MANAGER", "HR")
                .requestMatchers(HttpMethod.DELETE, "/api/users/**").hasAnyRole("ADMIN", "HR_MANAGER", "HR")
                .requestMatchers(HttpMethod.POST, ADMIN_RESOURCE_PATHS).hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, ADMIN_RESOURCE_PATHS).hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, ADMIN_RESOURCE_PATHS).hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, ADMIN_RESOURCE_PATHS).hasRole("ADMIN")
                .requestMatchers("/api/system-config", "/api/system-config/**").hasRole("ADMIN")

                // 回款/收款数据：综合部与管理员可写，管理角色可读
                .requestMatchers(HttpMethod.POST, FINANCE_RESOURCE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PUT, FINANCE_RESOURCE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, FINANCE_RESOURCE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, FINANCE_RESOURCE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(FINANCE_RESOURCE_PATHS).hasAnyRole("FINANCE", "ADMIN", "MANAGER", "PROJECT_MANAGER")

                // 项目合同属于财务资料：财务综合部/管理员可写；读取仍需认证并由控制器做项目对象级判断
                .requestMatchers(HttpMethod.POST, CONTRACT_WRITE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PUT, CONTRACT_WRITE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, CONTRACT_WRITE_PATHS).hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, CONTRACT_WRITE_PATHS).hasAnyRole("FINANCE", "ADMIN")

                // 报销财务审查：财务/管理员专属
                .requestMatchers(HttpMethod.POST, "/api/oa/reimbursement/*/finance-review").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/oa/reimbursement/finance-review-pending", "/api/oa/reimbursement/finance-statistics").hasAnyRole("FINANCE", "ADMIN")

                // 项目人力投入与报销统计报表：管理员、财务、部门/项目经理可读
                .requestMatchers("/api/reports/**").hasAnyRole("ADMIN", "FINANCE", "MANAGER", "PROJECT_MANAGER")

                // 预算写操作：保留读取给报销等登录场景，写操作至少要求管理/财务角色
                .requestMatchers(HttpMethod.POST, BUDGET_WRITE_PATHS).hasAnyAuthority("budget:edit:all", "ROLE_ADMIN", "ROLE_FINANCE", "ROLE_MANAGER", "ROLE_PROJECT_MANAGER")
                .requestMatchers(HttpMethod.PUT, BUDGET_WRITE_PATHS).hasAnyAuthority("budget:edit:all", "ROLE_ADMIN", "ROLE_FINANCE", "ROLE_MANAGER", "ROLE_PROJECT_MANAGER")
                .requestMatchers(HttpMethod.PATCH, BUDGET_WRITE_PATHS).hasAnyAuthority("budget:edit:all", "ROLE_ADMIN", "ROLE_FINANCE", "ROLE_MANAGER", "ROLE_PROJECT_MANAGER")
                .requestMatchers(HttpMethod.DELETE, BUDGET_WRITE_PATHS).hasAnyAuthority("budget:delete:all", "ROLE_ADMIN", "ROLE_FINANCE", "ROLE_MANAGER", "ROLE_PROJECT_MANAGER")

                // 外包与绩效奖金：至少限制为管理/财务/HR 角色，奖金发放仅财务或管理员
                .requestMatchers(HttpMethod.POST, OUTSOURCING_WRITE_PATHS).hasAnyRole("ADMIN", "FINANCE", "MANAGER", "PROJECT_MANAGER")
                .requestMatchers(HttpMethod.PUT, OUTSOURCING_WRITE_PATHS).hasAnyRole("ADMIN", "FINANCE", "MANAGER", "PROJECT_MANAGER")
                .requestMatchers(HttpMethod.PATCH, OUTSOURCING_WRITE_PATHS).hasAnyRole("ADMIN", "FINANCE", "MANAGER", "PROJECT_MANAGER")
                .requestMatchers(HttpMethod.DELETE, OUTSOURCING_WRITE_PATHS).hasAnyRole("ADMIN", "FINANCE", "MANAGER", "PROJECT_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/performance/bonuses/**", "/api/performance/distribute").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/performance/bonuses/**").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/performance/bonuses/**").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/performance/bonuses/**").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.POST, PERFORMANCE_WRITE_PATHS).hasAnyRole("ADMIN", "HR_MANAGER", "HR", "MANAGER")
                .requestMatchers(HttpMethod.PUT, PERFORMANCE_WRITE_PATHS).hasAnyRole("ADMIN", "HR_MANAGER", "HR", "MANAGER")
                .requestMatchers(HttpMethod.PATCH, PERFORMANCE_WRITE_PATHS).hasAnyRole("ADMIN", "HR_MANAGER", "HR", "MANAGER")
                .requestMatchers(HttpMethod.DELETE, PERFORMANCE_WRITE_PATHS).hasAnyRole("ADMIN", "HR_MANAGER", "HR", "MANAGER")

                // 项目写操作先要求登录；具体创建/管理/删除权限由 ProjectController 使用 ProjectPermissionEvaluator 做对象级判断
                // /batch/members 是按 ID 批量查询成员的读取接口，不能因为使用 POST 而被误判为写操作
                .requestMatchers(HttpMethod.POST, "/api/projects/batch/members").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/projects/*").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/projects/*/members/**", "/api/projects/*/tasks/**").authenticated()
                .requestMatchers(HttpMethod.POST, PROJECT_WRITE_PATHS).authenticated()
                .requestMatchers(HttpMethod.PUT, PROJECT_WRITE_PATHS).authenticated()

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
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) ->
                    writeErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "登录已过期，请重新登录"))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeErrorResponse(response, HttpServletResponse.SC_FORBIDDEN, "没有权限执行此操作"))
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }


    private void writeErrorResponse(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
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

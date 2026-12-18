package com.example.simpleoa.config;

import com.example.simpleoa.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SecurityConfigTest {

    @Test
    void corsConfigurationIncludesDefaultsAndExtraOriginPatterns() {
        SecurityConfig config = new SecurityConfig(
                mock(JwtAuthenticationFilter.class),
                Arrays.asList("https://oa.example.com", " ", "http://172.16.*.*:*", "http://localhost:*")
        );

        CorsConfigurationSource source = config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("POST", "/api/auth/login"));

        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOriginPatterns()).contains(
                "http://localhost:*",
                "http://192.168.*.*:*",
                "https://oa.example.com",
                "http://172.16.*.*:*"
        );
        assertThat(cors.getAllowedOriginPatterns()).doesNotContain("", " ");
        assertThat(cors.checkOrigin("https://oa.example.com")).isEqualTo("https://oa.example.com");
        assertThat(cors.checkOrigin("http://172.16.10.20:3000")).isEqualTo("http://172.16.10.20:3000");
        assertThat(cors.checkOrigin("https://untrusted.example.com")).isNull();
    }

    @Test
    void corsConfigurationWorksWhenExtraOriginPatternsEmpty() {
        SecurityConfig config = new SecurityConfig(
                mock(JwtAuthenticationFilter.class),
                Collections.emptyList()
        );

        CorsConfiguration cors = config.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest("POST", "/api/auth/login"));

        assertThat(cors).isNotNull();
        assertThat(cors.checkOrigin("http://localhost:3000")).isEqualTo("http://localhost:3000");
        assertThat(cors.checkOrigin("https://oa.example.com")).isNull();
    }
}

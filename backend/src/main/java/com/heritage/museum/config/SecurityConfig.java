package com.heritage.museum.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.heritage.museum.security.JwtAuthenticationFilter;
import com.heritage.museum.security.JwtService;
import com.heritage.museum.security.RestAuthHandlers;
import com.heritage.museum.repository.UserRepository;

/**
 * 路径级权限（粗粒度）。细粒度规则在 Service 层校验，
 * 例如编辑只能修改自己创建的内容、状态流转是否合法。
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
            UserRepository userRepository) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register").permitAll()
                        // 前台公开浏览：只返回已发布内容（Service 层过滤）；
                        // 评论只公开列表本身，/api/comments/mine 仍需登录
                        .requestMatchers(HttpMethod.GET,
                                "/api/items/**", "/api/inheritors/**", "/api/exhibitions/**",
                                "/api/categories/**", "/api/slots/**", "/api/stats/public/**",
                                "/api/comments").permitAll()
                        // 媒体通过 <img>/<video> 直接加载，无法携带 Authorization 头，读取接口公开
                        .requestMatchers(HttpMethod.GET, "/api/media/*/stream", "/api/media/*/thumbnail").permitAll()
                        // 系统管理
                        .requestMatchers("/api/admin/users/**", "/api/admin/slots/**",
                                "/api/admin/categories/**", "/api/admin/stats/**",
                                "/api/admin/reservations/**").hasRole("ADMIN")
                        // 审核台
                        .requestMatchers("/api/admin/audits/**").hasAnyRole("AUDITOR", "ADMIN")
                        // 内容后台（编辑写，审核员/管理员可查看）
                        .requestMatchers("/api/admin/**").hasAnyRole("EDITOR", "AUDITOR", "ADMIN")
                        // 媒体上传与媒体库
                        .requestMatchers("/api/media/**").hasAnyRole("EDITOR", "ADMIN")
                        // 收藏、评论、预约等个人功能：登录即可
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(RestAuthHandlers.entryPoint())
                        .accessDeniedHandler(RestAuthHandlers.accessDeniedHandler()))
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        // 视频分段播放需要前端能读到这些响应头
        config.setExposedHeaders(List.of("Content-Range", "Accept-Ranges", "Content-Length"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}

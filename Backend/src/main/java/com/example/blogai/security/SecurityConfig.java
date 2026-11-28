package com.example.blogai.security;

import com.example.blogai.security.jwt.JwtAuthFilter;
import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.security.oauth2.CustomOAuth2UserService;
import com.example.blogai.security.oauth2.OAuth2AuthenticationFailureHandler;
import com.example.blogai.security.oauth2.OAuth2AuthenticationSuccessHandler;
import com.example.blogai.user.UserRepository;

import com.example.blogai.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import javax.crypto.spec.SecretKeySpec;

@Configuration
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@EnableWebSecurity
// enables @PreAuthorize on admin-only endpoints (audit M-11)
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${jwt.secret}")
    @NonFinal
    private String secretKey;

    // Only endpoints that must work without an access token. /auth/me and
    // /auth/me/change-password used to be public through "/auth/**" (audit H-4).
    private String[] PUBLIC_ENDPOINTS = {
            "/auth/login", "/auth/login/verify-otp", "/auth/register", "/auth/introspect",
            "/auth/refresh-token", "/auth/logout", "/auth/oauth2/exchange",
            "/auth/verify-email", "/auth/resend-verification",
            "/blogs/4-viewest", "/ws/**",
            // liveness for the container healthcheck and the CD smoke test (status only, no details)
            "/actuator/health",
            // scraped by Prometheus/Alloy inside the Docker network; Caddy blocks it from the internet
            "/actuator/prometheus"
    };

    /**
     * Read-only pages anyone (and search engines) may load without signing in: the feed, a published
     * story, related stories, tag lists, sitemap and robots. GET only; the story path only matches a
     * UUID, so the author-only lists /blogs/draft, /blogs/publish and /blogs/author stay private.
     * Drafts and hidden stories are still refused by BlogService.findVisibleBlog.
     */
    private static final String[] PUBLIC_READ_ENDPOINTS = {
            "/blogs", "/blogs/related", "/blogs/{blogId:[0-9a-fA-F-]{36}}",
            "/tags", "/tags/top-views", "/tags/top-likes", "/tags/trending-groups",
            "/seo/sitemap.xml", "/seo/robots.txt"
    };

    /** Only public while springdoc is on; prod turns it off (audit 28/11 M-1). */
    private static final String[] API_DOC_ENDPOINTS = {
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
    };

    @Value("${springdoc.api-docs.enabled:true}")
    @NonFinal
    boolean apiDocsEnabled;

    private String[] publicEndpoints() {
        if (!apiDocsEnabled) return PUBLIC_ENDPOINTS;
        return java.util.stream.Stream.concat(java.util.Arrays.stream(PUBLIC_ENDPOINTS), java.util.Arrays.stream(API_DOC_ENDPOINTS))
                .toArray(String[]::new);
    }

    CustomOAuth2UserService customOAuth2UserService;
    OAuth2AuthenticationSuccessHandler successHandler;
    OAuth2AuthenticationFailureHandler failureHandler;
    JwtService jwtService;
    UserRepository userRepository;
    CorsConfig corsConfig;
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                .authorizeHttpRequests((request) ->
                        request.requestMatchers(publicEndpoints()).permitAll()
                                .requestMatchers(HttpMethod.GET, PUBLIC_READ_ENDPOINTS).permitAll()
                                // admin area: role here, @PreAuthorize on each controller, 2FA in AdminAccessInterceptor
                                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                                .anyRequest().authenticated()
                )
                .cors(cors -> cors.configurationSource(corsConfig.corsConfigurationSource()))
//                .oauth2ResourceServer(
//                        oauth2 -> oauth2.jwt(
//                                jwt -> jwt.decoder(jwtDecoder())
//                        ))
                .oauth2Login(oauth2 ->
                        oauth2.userInfoEndpoint(userInfo ->
                                userInfo.userService(customOAuth2UserService)
                        )
                                .successHandler(successHandler)
                                .failureHandler(failureHandler)
                )
                .csrf(AbstractHttpConfigurer::disable)
                // REST API: answer JSON 401/403 instead of redirecting to the OAuth2 login page.
                // A 302 here meant the frontend never saw a 401, so it never refreshed the token.
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) ->
                                writeError(res, HttpServletResponse.SC_UNAUTHORIZED, ErrorCode.UNAUTHORIZED))
                        .accessDeniedHandler((req, res, e) ->
                                writeError(res, HttpServletResponse.SC_FORBIDDEN, ErrorCode.FORBIDDEN))
                )
                .addFilterBefore(
                        new JwtAuthFilter(jwtService, userRepository),
                        UsernamePasswordAuthenticationFilter.class
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                );

        return http.build();
    }

    private static void writeError(HttpServletResponse res, int status, ErrorCode code) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"code\":" + code.getCode() + ",\"message\":\"" + code.getMessage() + "\"}");
    }

    @Bean
    PasswordEncoder passwordEncode(){
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    JwtDecoder jwtDecoder(){
        SecretKeySpec scKeySpec = new SecretKeySpec(
                secretKey.getBytes(), "HmacSHA256"
        );

        return NimbusJwtDecoder
                .withSecretKey(scKeySpec)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
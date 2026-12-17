package com.pdl.reportlayer.security;

import com.pdl.reportlayer.security.auth0.Auth0JwtAuthenticationFilter;
import io.swagger.v3.oas.models.servers.Server;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(
    prePostEnabled = true,
    securedEnabled = true,
    jsr250Enabled = true
)
@RequiredArgsConstructor
public class Auth0SecurityConfig {

    private final Auth0JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${application.security.auth-enabled:true}")
    private boolean authEnabled;

    @Value("#{'${application.security.public-paths:}'.split(',')}")
    private List<String> publicPaths;
    
    @Value("#{'${application.security.cors.allowed-origins}'.split(',')}")
    private List<String> allowedOrigins;
    
    @Value("#{'${application.security.cors.allowed-methods}'.split(',')}")
    private List<String> allowedMethods;
    
    @Value("#{'${application.security.cors.allowed-headers}'.split(',')}")
    private List<String> allowedHeaders;
    
    @Value("#{'${application.security.cors.exposed-headers}'.split(',')}")
    private List<String> exposedHeaders;
    
    @Value("${application.security.cors.allow-credentials}")
    private boolean allowCredentials;
    
    @Value("${application.security.cors.max-age}")
    private long corsMaxAge;

    @Value("${springdoc.server.url:http://localhost:8080}")
    private String serverUrl;

    @Value("${springdoc.server.description:Local Development}")
    private String serverDescription;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!authEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> {
                if (publicPaths != null && !publicPaths.isEmpty()) {
                    String[] paths = publicPaths.stream()
                            .map(String::trim)
                            .filter(path -> !path.isEmpty())
                            .toArray(String[]::new);
                    if (paths.length > 0) {
                        // Force AntPathRequestMatcher for public paths
                        for (String path : paths) {
                            auth.requestMatchers(AntPathRequestMatcher.antMatcher(path)).permitAll();
                        }
                    }
                }

                // ALWAYS allow these critical paths using absolute Ant Matchers
                auth.requestMatchers(
                        AntPathRequestMatcher.antMatcher("/actuator/health/**"),
                        AntPathRequestMatcher.antMatcher("/actuator/prometheus"),
                        AntPathRequestMatcher.antMatcher("/actuator/metrics/**"),
                        AntPathRequestMatcher.antMatcher("/actuator/info/**"),
                        AntPathRequestMatcher.antMatcher("/actuator/loggers/**"),
                        AntPathRequestMatcher.antMatcher("/swagger-ui/**"),
                        AntPathRequestMatcher.antMatcher("/api-docs/**"),
                        AntPathRequestMatcher.antMatcher("/v3/api-docs/**")
                ).permitAll();

                // All other endpoints require authentication
                auth.anyRequest().authenticated();
            })
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"Unauthorized: " + authException.getMessage() + "\"}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(403);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"Access denied: " + accessDeniedException.getMessage() + "\"}");
                })
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Change this from setAllowedOrigins to setAllowedOriginPatterns (Spring Boot provides a specific method
        // called setAllowedOriginPatterns to safely handle wildcard origins when credentials are enabled)
        configuration.setAllowedOriginPatterns(allowedOrigins);

        configuration.setAllowedMethods(allowedMethods);
        configuration.setAllowedHeaders(allowedHeaders);
        configuration.setExposedHeaders(exposedHeaders);
        configuration.setAllowCredentials(allowCredentials);
        configuration.setMaxAge(corsMaxAge);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PDL Report Layer")
                        .version("1.0")
                        .description("Report Layer APIs."))
                .servers(List.of(
                        new Server().url(serverUrl).description(serverDescription)
                ))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .name("bearerAuth")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste your JWT token here (Do NOT type 'Bearer ')")
                        )
                );
    }
}
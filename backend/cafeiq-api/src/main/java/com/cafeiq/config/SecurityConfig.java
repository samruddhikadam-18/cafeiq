package com.cafeiq.config;

import com.cafeiq.security.GuestSessionStore;
import com.cafeiq.security.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String GUEST_SESSION_COOKIE = "CAFEIQ_GUEST_SESSION";
    public static final String GUEST_SESSION_HEADER = "X-Guest-Session";

    @Value("${cafeiq.cors.allowed-origins:http://localhost:5173,http://localhost:3000}")
    private String allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOriginPatterns(Arrays.asList(allowedOrigins.split(",")));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("*"));
        cfg.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService, GuestSessionStore guestStore) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(
                    "/actuator/health",
                    "/actuator/info",
                    "/swagger-ui/**",
                    "/v3/api-docs/**",
                    "/h2-console/**",
                    "/api/auth/**",
                    "/api/guest-sessions/**",
                    "/api/events/stream",
                    "/api/events",
                    "/api/menu",
                    "/api/menu/categories",
                    "/api/tables/available",
                    "/api/tables",
                    "/api/ai/**",
                    "/api/feedback"
                ).permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.POST,
                    "/api/visits",
                    "/api/visits/*/qr-token",
                    "/api/visits/*/table",
                    "/api/orders",
                    "/api/payments",
                    "/api/agent-logs"
                ).permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET,
                    "/api/visits/*",
                    "/api/visits/by-code/*",
                    "/api/visits/*/orders",
                    "/api/visits/*/bill",
                    "/api/orders/*"
                ).permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/orders/*/cancel").permitAll()
                // AI service internal MCP reads & role-restricted endpoints
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/analytics/**").hasRole("OWNER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/agent-logs").hasRole("OWNER")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/menu/items", "/api/inventory", "/api/inventory/*/restock").hasRole("OWNER")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/menu/items/*").hasRole("OWNER")
                .requestMatchers(org.springframework.http.HttpMethod.PUT, "/api/menu/items/*/recipe").hasRole("OWNER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/inventory/**").hasAnyRole("OWNER", "CHEF", "WAITER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/kitchen/**").hasAnyRole("OWNER", "CHEF", "WAITER")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/kitchen/**").hasAnyRole("OWNER", "CHEF", "WAITER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/staff/**").hasAnyRole("OWNER", "WAITER", "RECEPTIONIST", "CHEF")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/staff/**").hasAnyRole("OWNER", "WAITER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/payments").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/payments/*/verify", "/api/visits/*/checkout").hasAnyRole("OWNER", "CASHIER", "GUEST")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/tables/*/release").hasAnyRole("OWNER", "RECEPTIONIST", "WAITER")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/visits").hasAnyRole("OWNER", "RECEPTIONIST", "WAITER", "CASHIER", "CHEF")
                .requestMatchers("/api/visits/waiting-list/**").hasAnyRole("OWNER", "RECEPTIONIST")
                .anyRequest().authenticated()
            )
            .addFilterBefore(new CafeIqAuthFilter(jwtService, guestStore), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    static class CafeIqAuthFilter extends OncePerRequestFilter {
        private final JwtService jwtService;
        private final GuestSessionStore guestStore;

        CafeIqAuthFilter(JwtService jwtService, GuestSessionStore guestStore) {
            this.jwtService = jwtService;
            this.guestStore = guestStore;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String authHeader = req.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);
                Optional<Map<String, Object>> claimsOpt = jwtService.validateAndParse(token);
                if (claimsOpt.isPresent()) {
                    Map<String, Object> claims = claimsOpt.get();
                    String role = String.valueOf(claims.get("role"));
                    var auth = new UsernamePasswordAuthenticationToken(
                            claims.get("sub"),
                            claims,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    req.setAttribute("staffUserId", ((Number) claims.get("uid")).longValue());
                    req.setAttribute("staffRole", role);
                }
            } else {
                String guestToken = req.getHeader(GUEST_SESSION_HEADER);
                if ((guestToken == null || guestToken.isBlank()) && req.getCookies() != null) {
                    for (Cookie c : req.getCookies()) {
                        if (GUEST_SESSION_COOKIE.equals(c.getName())) {
                            guestToken = c.getValue();
                            break;
                        }
                    }
                }
                if (guestToken != null && !guestToken.isBlank()) {
                    guestStore.getSession(guestToken).ifPresent(gs -> {
                        var auth = new UsernamePasswordAuthenticationToken(
                                "guest:" + gs.visitCode(),
                                gs,
                                List.of(new SimpleGrantedAuthority("ROLE_GUEST"))
                        );
                        SecurityContextHolder.getContext().setAuthentication(auth);
                        req.setAttribute("guestSession", gs);
                    });
                }
            }
            chain.doFilter(req, res);
        }
    }
}

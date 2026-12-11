package omniseller.omniseller_be.common.config;

import omniseller.omniseller_be.common.security.JwtAuthFilter;
import omniseller.omniseller_be.common.security.WorkspaceAuthorizationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final WorkspaceAuthorizationFilter workspaceAuthorizationFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter,
                          WorkspaceAuthorizationFilter workspaceAuthorizationFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.workspaceAuthorizationFilter = workspaceAuthorizationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/google").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/invitations/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/invitations/accept").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/billing/payos/webhook").permitAll()
                .requestMatchers("/api/plans").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/site/content", "/api/site/assets/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"success\":false,\"status\":401,\"message\":\"Unauthorized\",\"error\":\"Unauthorized\"}");
                })
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(workspaceAuthorizationFilter, JwtAuthFilter.class);
        return http.build();
    }

    @Bean
    public FilterRegistrationBean<WorkspaceAuthorizationFilter> workspaceAuthorizationFilterRegistration(
            WorkspaceAuthorizationFilter filter) {
        FilterRegistrationBean<WorkspaceAuthorizationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

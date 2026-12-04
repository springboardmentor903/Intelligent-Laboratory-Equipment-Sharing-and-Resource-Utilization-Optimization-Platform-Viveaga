
package com.labresource.platform.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // CORS configuration for React frontend
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(List.of(
                "http://localhost:5173",
                "http://127.0.0.1:5173"
        ));

        config.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
        ));

        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .cors(cors -> cors.configurationSource(
                        corsConfigurationSource()
                ))

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                (request, response, authException) -> {
                                    response.sendError(
                                            HttpStatus.UNAUTHORIZED.value(),
                                            "Unauthorized: Please provide a valid JWT token"
                                    );
                                }
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Public registration and login
                        .requestMatchers("/api/auth/**").permitAll()

                        // Public institution list
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/institutions"
                        ).permitAll()

                        // WebSocket handshake
                        .requestMatchers("/ws", "/ws/**").permitAll()

                        // Short-lived signed file download links (token validated cryptographically)
                        .requestMatchers(HttpMethod.GET, "/api/files/download").permitAll()

                        // CORS preflight
                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/**"
                        ).permitAll()

                        // Student test endpoint
                        .requestMatchers("/api/test/student")
                        .hasRole("RESEARCHER_STUDENT")

                        // Technician test endpoint
                        .requestMatchers("/api/test/technician")
                        .hasRole("LAB_TECHNICIAN")

                        // Lab Manager test endpoint
                        .requestMatchers("/api/test/manager")
                        .hasRole("LAB_MANAGER")

                        // Department Head test endpoint
                        .requestMatchers("/api/test/department-head")
                        .hasRole("DEPARTMENT_HEAD")

                        // Institution Administrator test endpoint
                        .requestMatchers("/api/test/institution-admin")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        // System Administrator test endpoint
                        .requestMatchers("/api/test/system-admin")
                        .hasRole("SYSTEM_ADMINISTRATOR")

                        // =====================================
                        // ROLE REQUEST SECURITY
                        // =====================================

                        // View pending requests:
                        // System Admin and Institution Admin
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/role-requests/pending"
                        )
                        .hasAnyRole(
                                "SYSTEM_ADMINISTRATOR",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        // Approve or reject requests:
                        // Service validates the actual administrator
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/role-requests/*/review"
                        )
                        .hasAnyRole(
                                "SYSTEM_ADMINISTRATOR",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        // Authenticated users can submit requests
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/role-requests"
                        )
                        .authenticated()

                        // =====================================
                        // OPERATING HOURS
                        // =====================================

                        // View operating hours
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/equipment/*/operating-hours"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "SYSTEM_ADMINISTRATOR",
                                "DEPARTMENT_HEAD"
                        )

                        // Update operating hours
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/equipment/*/operating-hours"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "SYSTEM_ADMINISTRATOR"
                        )

                        // =====================================
                        // EQUIPMENT MANAGEMENT
                        // =====================================

                        // Only Lab Manager can add equipment
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/equipment"
                        )
                        .hasRole("LAB_MANAGER")

                        // Only Lab Manager and System Admin can update equipment
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/equipment/*"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "SYSTEM_ADMINISTRATOR"
                        )

                        // Only Lab Manager can change equipment status
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/equipment/*/status"
                        )
                        .hasRole("LAB_MANAGER")

                        // =====================================
                        // BOOKING MANAGEMENT
                        // =====================================

                        // Only Lab Manager can approve or reject bookings
                        .requestMatchers(
                                "/api/bookings/*/approve",
                                "/api/bookings/*/reject"
                        )
                        .hasRole("LAB_MANAGER")

                        // =====================================
                        // MAINTENANCE MANAGEMENT
                        // =====================================
                        // SYSTEM_ADMINISTRATOR must NOT have Maintenance access.

                        // Maintenance requests: submit and personal list
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/maintenance/requests"
                        )
                        .hasAnyRole(
                                "RESEARCHER_STUDENT",
                                "DEPARTMENT_HEAD",
                                "LAB_TECHNICIAN"
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/requests/my",
                                "/api/maintenance/requests/my/**"
                        )
                        .hasAnyRole(
                                "RESEARCHER_STUDENT",
                                "DEPARTMENT_HEAD",
                                "LAB_TECHNICIAN"
                        )

                        // Maintenance requests: manager queue & review
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/requests/manager"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/maintenance/requests/*/approve",
                                "/api/maintenance/requests/*/reject"
                        )
                        .hasRole("LAB_MANAGER")

                        // Work orders: read access
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/work-orders/assigned-to-me"
                        )
                        .hasRole("LAB_TECHNICIAN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/work-orders",
                                "/api/maintenance/work-orders/*",
                                "/api/maintenance/work-orders/*/service-logs",
                                "/api/maintenance/work-orders/*/preview-start",
                                "/api/maintenance/work-orders/*/preview-extend",
                                "/api/maintenance/work-orders/equipment/**",
                                "/api/maintenance/work-orders/status/**"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "LAB_TECHNICIAN"
                        )

                        // Work orders: create, assign, cancel (Lab Manager)
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/maintenance/work-orders"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/maintenance/work-orders/*/assign",
                                "/api/maintenance/work-orders/*/cancel"
                        )
                        .hasRole("LAB_MANAGER")

                        // Work orders: start & complete (Technician)
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/maintenance/work-orders/*/start",
                                "/api/maintenance/work-orders/*/complete"
                        )
                        .hasRole("LAB_TECHNICIAN")

                        // Work orders: extend & add service logs
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/maintenance/work-orders/*/extend"
                        )
                        .hasAnyRole(
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/maintenance/work-orders/*/service-logs"
                        )
                        .hasAnyRole(
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER"
                        )

                        // Technicians dropdown & workload for maintenance
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/technicians",
                                "/api/maintenance/technicians/workload"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        // Technician My Tasks
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/technician/tasks",
                                "/api/technician/tasks/**"
                        )
                        .hasRole("LAB_TECHNICIAN")

                        // Calibration overview, reminders, work orders & records
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/calibration/overview",
                                "/api/calibration/reminders",
                                "/api/equipment/*/calibrations"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD",
                                "LAB_TECHNICIAN"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/calibration/work-orders/*"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/equipment/*/calibrations"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "LAB_TECHNICIAN"
                        )

                        // File storage (authenticated endpoints; download uses signed token)
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/files/work-order/*"
                        )
                        .hasAnyRole(
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/files/equipment/*",
                                "/api/files/*/download-link"
                        )
                        .hasAnyRole(
                                "RESEARCHER_STUDENT",
                                "DEPARTMENT_HEAD",
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/files/upload"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "LAB_TECHNICIAN"
                        )

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/files/*",
                                "/api/equipment/*/documents/*"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "LAB_TECHNICIAN"
                        )

                        // Preventive maintenance schedules
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/schedules",
                                "/api/maintenance/schedules/**"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "LAB_TECHNICIAN"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/maintenance/schedules"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/maintenance/schedules/*"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/maintenance/schedules/*/activate",
                                "/api/maintenance/schedules/*/deactivate"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/maintenance/schedules/*"
                        )
                        .hasRole("LAB_MANAGER")

                        // Maintenance history & analytics
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/analytics/history"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD",
                                "LAB_TECHNICIAN"
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/analytics/**"
                        )
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD"
                        )

                        // Legacy maintenance endpoints (excluding SYSTEM_ADMINISTRATOR)
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance",
                                "/api/maintenance/",
                                "/api/maintenance/upcoming",
                                "/api/maintenance/equipment/**",
                                "/api/maintenance/status/**",
                                "/api/maintenance/type/**"
                        )
                        .hasAnyRole(
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER",
                                "DEPARTMENT_HEAD",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/maintenance/schedule"
                        )
                        .hasRole("LAB_MANAGER")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/maintenance/*/start",
                                "/api/maintenance/*/complete"
                        )
                        .hasAnyRole(
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/maintenance/*/cancel"
                        )
                        .hasRole("LAB_MANAGER")

                        // Deny any other maintenance endpoint explicitly
                        .requestMatchers("/api/maintenance/**")
                        .hasAnyRole(
                                "LAB_MANAGER",
                                "INSTITUTION_ADMINISTRATOR",
                                "LAB_TECHNICIAN"
                        )

                        // ==========================================
                        // PHASE 3: FINANCE, CHARGES, COSTS, BUDGETS & INVOICES
                        // ==========================================

                        .requestMatchers(HttpMethod.GET, "/api/finance/config")
                        .authenticated()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/usage-charges/my",
                                "/api/usage-charges/my/summary"
                        )
                        .hasAnyRole(
                                "RESEARCHER_STUDENT",
                                "LAB_TECHNICIAN",
                                "LAB_MANAGER",
                                "DEPARTMENT_HEAD",
                                "INSTITUTION_ADMINISTRATOR"
                        )

                        .requestMatchers(HttpMethod.GET, "/api/usage-charges/**")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(HttpMethod.GET, "/api/costs/**")
                        .hasAnyRole(
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD",
                                "LAB_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/department-budgets",
                                "/api/department-budgets/**"
                        )
                        .hasAnyRole(
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/department-budgets",
                                "/api/department-budgets/**"
                        )
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/department-budgets/**"
                        )
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(HttpMethod.GET, "/api/financial-summary", "/api/invoices/summary", "/api/invoices/preview", "/api/invoices/issued", "/api/invoices/received", "/api/invoices/drafts", "/api/invoices/issuer/**", "/api/invoices/receiver/**")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/invoices",
                                "/api/invoices/*"
                        )
                        .hasAnyRole(
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD"
                        )

                        .requestMatchers(HttpMethod.GET, "/api/invoices/**")
                        .hasAnyRole(
                                "INSTITUTION_ADMINISTRATOR",
                                "DEPARTMENT_HEAD"
                        )

                        .requestMatchers(HttpMethod.POST, "/api/invoices/**")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(HttpMethod.PUT, "/api/invoices/**")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        // ==========================================
                        // PHASE 4: NOTIFICATIONS, PROFILE & AGREEMENT REVOCATION
                        // ==========================================

                        .requestMatchers("/api/notifications", "/api/notifications/**")
                        .authenticated()

                        .requestMatchers("/api/notification-preferences", "/api/notification-preferences/**")
                        .authenticated()

                        .requestMatchers("/api/notification-devices", "/api/notification-devices/**")
                        .authenticated()

                        .requestMatchers("/api/profile", "/api/profile/**")
                        .authenticated()

                        .requestMatchers(HttpMethod.GET, "/api/sharing/agreements")
                        .hasAnyRole("INSTITUTION_ADMINISTRATOR", "LAB_MANAGER", "DEPARTMENT_HEAD")

                        .requestMatchers(HttpMethod.PUT, "/api/sharing/agreements/*/revoke")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        .requestMatchers(HttpMethod.PUT, "/api/sharing/grants/*/revoke")
                        .hasAnyRole("INSTITUTION_ADMINISTRATOR", "LAB_MANAGER")

                        // ==========================================
                        // PHASE 5 (T6): DASHBOARDS & RECOMMENDATIONS
                        // ==========================================

                        .requestMatchers(HttpMethod.GET, "/api/dashboard/researcher")
                        .hasRole("RESEARCHER_STUDENT")

                        .requestMatchers(HttpMethod.GET, "/api/dashboard/manager")
                        .hasAnyRole("LAB_MANAGER", "DEPARTMENT_HEAD")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/dashboard/institution",
                                "/api/dashboard/institution/procurement",
                                "/api/dashboard/institution/lifecycle",
                                "/api/dashboard/institution/system"
                        )
                        .hasAnyRole("INSTITUTION_ADMINISTRATOR", "SYSTEM_ADMINISTRATOR")

                        .requestMatchers("/api/dashboard/institution/system/**")
                        .hasRole("INSTITUTION_ADMINISTRATOR")

                        // Spring Boot error endpoint
                        .requestMatchers("/error").permitAll()

                        // All remaining endpoints require authentication
                        .anyRequest().authenticated()
                )

                // Existing OAuth2 login configuration
                .oauth2Login(oauth2 -> oauth2
                        .defaultSuccessUrl(
                                "http://localhost:5173",
                                true
                        )
                )

                // Add JWT authentication filter
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}

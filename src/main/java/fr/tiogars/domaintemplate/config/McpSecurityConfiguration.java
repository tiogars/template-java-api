package fr.tiogars.domaintemplate.config;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import fr.tiogars.domaintemplate.settings.mcp.McpAccessService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
class McpSecurityConfiguration {

    private static final String MCP_ACCESS = "MCP_ACCESS";

    @Bean
    @Order(1)
    SecurityFilterChain mcpSecurityFilterChain(HttpSecurity http, McpAccessService access,
            @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String endpoint,
            @Value("${spring.ai.mcp.server.protocol}") String protocol) throws Exception {
        if (!"STATELESS".equalsIgnoreCase(protocol)) {
            throw new IllegalStateException("MCP access protection requires the STATELESS transport");
        }
        return http.securityMatcher(endpoint)
                .csrf(csrf -> csrf.disable())
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                }))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().hasAuthority(MCP_ACCESS))
                .addFilterBefore(new McpBearerFilter(access), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private static final class McpBearerFilter extends OncePerRequestFilter {

        private final McpAccessService access;

        McpBearerFilter(McpAccessService access) {
            this.access = access;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            // Only native MCP clients are supported; reject browser origins (including "null").
            if (request.getHeader(HttpHeaders.ORIGIN) != null) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            String value = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (value != null && value.regionMatches(true, 0, "Bearer ", 0, 7) && access.accepts(value.substring(7))) {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        "mcp", null, List.of(new SimpleGrantedAuthority(MCP_ACCESS))));
                SecurityContextHolder.setContext(context);
            }
            chain.doFilter(request, response);
        }
    }
}

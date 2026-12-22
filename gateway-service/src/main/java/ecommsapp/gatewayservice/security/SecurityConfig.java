package ecommsapp.gatewayservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * First line of defence: nothing goes through the gateway without a valid Keycloak token.
 * Fine-grained rules (own requests only, advisor-only decisions...) are enforced again by each
 * microservice, which validates the same token forwarded in the Authorization header.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);

        return http
                .csrf(csrf -> csrf.disable())
                .authorizeExchange(exchanges -> exchanges
                        // CORS preflight requests carry no token; the gateway CORS configuration answers them.
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        // Internal endpoints are never exposed to the browser.
                        .pathMatchers("/*/mcp", "/*/mcp/**", "/*/h2-console/**", "/*/actuator/**").denyAll()
                        // Customer data and the AI assistant (which can read every account) are for advisors.
                        .pathMatchers("/CUSTOMER-SERVICE/**", "/EBANK-BOT/**").hasRole("CONSEILLER")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                new ReactiveJwtAuthenticationConverterAdapter(converter))))
                .build();
    }

    /** Maps the Keycloak claim {@code realm_access.roles} to Spring authorities {@code ROLE_xxx}. */
    private static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        Object roles = realmAccess == null ? null : realmAccess.get("roles");
        if (roles instanceof Collection<?> names) {
            for (Object name : names) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + name));
            }
        }
        return authorities;
    }
}

package ecommsapp.creditservice.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/**
 * Resolves the verified E-Bank identity of the caller from his Keycloak token.
 * The customer id is never read from the request body or from a query parameter.
 */
@Component
@ConfigurationProperties(prefix = "ebank.security")
public class CustomerIdentity {

    /** Fallback username -> customer id (see application.yml). */
    private Map<String, Long> customerIds = new HashMap<>();

    public Map<String, Long> getCustomerIds() {
        return customerIds;
    }

    public void setCustomerIds(Map<String, Long> customerIds) {
        this.customerIds = customerIds;
    }

    public Long customerId(Jwt jwt) {
        Object claim = jwt.getClaim("customer_id");
        if (claim != null) {
            try {
                return Double.valueOf(String.valueOf(claim).trim()).longValue();
            } catch (NumberFormatException ignored) {
                // fall through to the username mapping
            }
        }
        Long mapped = customerIds.get(username(jwt));
        if (mapped != null) {
            return mapped;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Aucun client E-Bank n'est associé à ce compte (claim customer_id absent).");
    }

    public String username(Jwt jwt) {
        String username = jwt.getClaimAsString("preferred_username");
        return username != null ? username : jwt.getSubject();
    }
}

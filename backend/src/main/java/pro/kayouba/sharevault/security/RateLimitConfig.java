package pro.kayouba.sharevault.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pro.kayouba.sharevault.service.IpHasher;

/**
 * Le filtre n'est enregistré que sur les endpoints accessibles sans compte, cibles d'énumération et de forçage.
 */
@Configuration
public class RateLimitConfig {

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilter(RateLimitProperties properties, IpHasher ipHasher,
                                                                   ObjectMapper objectMapper) {
        FilterRegistrationBean<RateLimitFilter> registration =
                new FilterRegistrationBean<>(new RateLimitFilter(properties, ipHasher, objectMapper));
        registration.addUrlPatterns("/api/public/*", "/api/auth/login", "/api/auth/register");
        return registration;
    }
}

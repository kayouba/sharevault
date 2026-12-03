package pro.kayouba.sharevault.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import pro.kayouba.sharevault.service.IpHasher;

class RateLimitFilterTest {

    private static final IpHasher IP_HASHER = new IpHasher("test-salt-with-at-least-32-characters");

    private static RateLimitFilter filter(int capacity, int maxTrackedClients) {
        return new RateLimitFilter(new RateLimitProperties(capacity, Duration.ofMinutes(1), maxTrackedClients),
                IP_HASHER, new ObjectMapper());
    }

    private static MockHttpServletResponse call(RateLimitFilter filter, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/public/token/download");
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void allowsRequestsUpToCapacityThenAnswersTooManyRequests() throws Exception {
        RateLimitFilter filter = filter(2, 100);

        assertThat(call(filter, "203.0.113.7").getStatus()).isEqualTo(200);
        assertThat(call(filter, "203.0.113.7").getStatus()).isEqualTo(200);
        MockHttpServletResponse refused = call(filter, "203.0.113.7");

        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(refused.getHeader("Retry-After")).isNotBlank();
        assertThat(refused.getContentAsString()).contains("\"status\":429");
    }

    @Test
    void eachClientHasItsOwnBucket() throws Exception {
        RateLimitFilter filter = filter(1, 100);

        assertThat(call(filter, "203.0.113.7").getStatus()).isEqualTo(200);
        assertThat(call(filter, "198.51.100.4").getStatus()).isEqualTo(200);
        assertThat(call(filter, "203.0.113.7").getStatus()).isEqualTo(429);
    }

    @Test
    void numberOfTrackedClientsIsBounded() throws Exception {
        RateLimitFilter filter = filter(1, 2);
        call(filter, "203.0.113.1");
        call(filter, "203.0.113.2");
        call(filter, "203.0.113.3");

        assertThat(filter.trackedClients()).isEqualTo(2);
    }
}

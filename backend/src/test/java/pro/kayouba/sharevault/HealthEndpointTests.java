package pro.kayouba.sharevault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.HealthEndpointGroups;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HealthEndpointTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private HealthEndpointGroups groups;

    @Test
    void livenessIsPublicAndUp() throws Exception {
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void livenessDoesNotQueryTheDatabaseButFullHealthDoes() {
        // Le contrôle de santé de l'hébergeur ne doit pas réveiller la base toutes les quelques secondes.
        assertThat(groups.get("liveness").isMember("db")).isFalse();
        assertThat(groups.getPrimary().isMember("db")).isTrue();
    }
}

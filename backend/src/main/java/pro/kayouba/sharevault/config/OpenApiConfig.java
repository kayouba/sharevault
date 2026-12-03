package pro.kayouba.sharevault.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer-jwt";

    /**
     * Serveur relatif : Swagger UI appelle l'origine de la page, quel que soit le proxy ou le port public.
     */
    @Bean
    public OpenAPI shareVaultOpenApi() {
        return new OpenAPI()
                .info(new Info().title("ShareVault API").version("v1")
                        .description("Partage de documents à accès contrôlé et journal d'accès chaîné."))
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}

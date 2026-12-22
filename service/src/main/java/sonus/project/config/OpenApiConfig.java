package sonus.project.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI sonusOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sonus Service API")
                        .description("REST API платформы сотрудников концертных площадок")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(
                        SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Access-токен из POST /api/v1/auth/login")
                ))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}

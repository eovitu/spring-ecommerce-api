package com.e.commerce.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentação com autenticação Bearer, para testar rotas protegidas pelo Swagger UI. */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI openAPI(
            @Value("${demo.user.email:}") String demoEmail,
            @Value("${demo.user.password:}") String demoPassword
    ) {
        return new OpenAPI()
                .info(new Info()
                        .title("E-commerce API")
                        .version("v1")
                        .description(description(demoEmail, demoPassword)))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    private static String description(String demoEmail, String demoPassword) {
        String base = "Catálogo, pedidos, reserva de estoque e pagamentos simulados.";
        if (demoEmail.isBlank()) {
            return base;
        }
        return base + """


                **Como testar**

                1. Em `POST /auth/login`, entre com `%s` e `%s`.
                2. Copie o `token` da resposta e cole no botão **Authorize**.
                3. Em `GET /api/v1/products`, copie o `id` de um produto e crie um pedido em `POST /orders`.
                4. Veja o estoque reservado voltar 15 minutos depois, se o pedido não for pago.

                Este ambiente é público e compartilhado. Não cadastre dados pessoais.
                """.formatted(demoEmail, demoPassword);
    }
}

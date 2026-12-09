package com.manuel.zaguan_inmobiliarias.config;

import com.manuel.zaguan_inmobiliarias.service.auth.AuthCookieService;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

//Titulo y seguridad de la documentacion de Swagger (/swagger-ui.html). Los grupos salen del
//@Tag de cada controller y los endpoints publicos llevan @SecurityRequirements() vacio
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "cookieAuth";

    @Bean
    public OpenAPI openAPI() {
        //El JWT viaja en la cookie "token" que pone el login, no en un header Authorization:
        //el esquema lo documenta asi. Para probar en Swagger alcanza con hacer el POST de login
        //desde la misma pagina: el navegador guarda la cookie y la manda en los siguientes
        SecurityScheme cookieAuth = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.COOKIE)
                .name(AuthCookieService.NAME)
                .description("JWT en la cookie que devuelve POST /api/auth/login");

        return new OpenAPI()
                .info(new Info()
                        .title("Zaguán API")
                        .version("1.0")
                        .description("API REST para gestión inmobiliaria: propiedades, contratos, CRM y analíticas"))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME, cookieAuth))
                //Requisito global: todos los endpoints muestran el candado salvo los marcados como publicos
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }

    //Orden de los grupos en Swagger. Sin esto salen en el orden en que Spring encuentra los
    //controllers. Corre al final, cuando springdoc ya junto los @Tag de todos los controllers
    @Bean
    public OpenApiCustomizer tagOrder() {
        return openApi -> {
            List<Tag> tags = new ArrayList<>(openApi.getTags());
            tags.sort(Comparator.comparingInt(tag -> TAG_ORDER.indexOf(tag.getName())));
            openApi.setTags(tags);
        };
    }

    private static final List<String> TAG_ORDER = List.of(
            "Autenticación", "Usuarios", "Agencias", "Alta de agencias",
            "Propiedades", "Fotos de propiedades", "Precios de propiedades", "Propietarios",
            "Personas", "Contratos", "Partes de contrato",
            "CRM", "Ofertas", "Alertas CRM", "Analíticas");
}

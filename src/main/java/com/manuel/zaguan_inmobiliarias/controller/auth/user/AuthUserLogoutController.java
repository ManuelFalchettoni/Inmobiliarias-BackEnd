package com.manuel.zaguan_inmobiliarias.controller.auth.user;

import com.manuel.zaguan_inmobiliarias.service.auth.AuthCookieService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

//No hay nada que buscar ni guardar, solo borrar la cookie.
//La cookie es HttpOnly, asi que el front no la puede borrar: la tiene que pisar el backend.
//AuthCookieService la arma con los mismos atributos que la del login y maxAge 0, que el navegador
//toma como "borrala"
@Tag(name = "Autenticación", description = "Login, logout, registro y recuperación de contraseña")
@SecurityRequirements() //Publico: sin candado en Swagger
@RestController
@RequestMapping("/api/auth/logout")
@AllArgsConstructor
public class AuthUserLogoutController {
    private final AuthCookieService authCookieService;

    @Operation(summary = "Cerrar sesión")
    @PostMapping
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookieService.logout())
                .build();
    }
}

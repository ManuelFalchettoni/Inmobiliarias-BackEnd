package com.manuel.zaguan_inmobiliarias.controller.auth.user;

import com.manuel.zaguan_inmobiliarias.service.auth.AuthCookieService;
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
@RestController
@RequestMapping("/api/auth/logout")
@AllArgsConstructor
public class AuthUserLogoutController {
    private final AuthCookieService authCookieService;

    @PostMapping
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookieService.logout())
                .build();
    }
}

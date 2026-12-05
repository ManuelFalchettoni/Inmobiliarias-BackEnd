package com.manuel.zaguan_inmobiliarias.service.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;

//Arma la cookie del token, la misma para el login y el logout: el navegador solo la pisa si
//coinciden nombre, path, Secure y SameSite. Secure y SameSite salen de la config porque en local
//(http) no puede ir Secure, y en produccion con el front en otro dominio tiene que ir SameSite=None,
//que el navegador solo acepta junto con Secure
@Service
public class AuthCookieService {
    public static final String NAME = "token";

    private final boolean secure;
    private final String sameSite;
    private final Duration rememberFor;

    public AuthCookieService(@Value("${app.cookie.secure}") boolean secure,
                             @Value("${app.cookie.same-site}") String sameSite,
                             @Value("${jwt.expiration}") long jwtExpirationMs) {
        if ("None".equalsIgnoreCase(sameSite) && !secure) {
            throw new IllegalStateException("app.cookie.same-site=None requires app.cookie.secure=true");
        }
        this.secure = secure;
        this.sameSite = sameSite;
        //Con "recordarme" la cookie dura lo mismo que el token: mas no sirve, menos lo corta antes
        this.rememberFor = Duration.ofMillis(jwtExpirationMs);
    }

    //Sin "recordarme" es cookie de sesion: se borra al cerrar el navegador
    public String login(String token, boolean remember) {
        ResponseCookie.ResponseCookieBuilder cookie = base(token);
        if (remember) cookie.maxAge(rememberFor);
        return cookie.build().toString();
    }

    //maxAge 0: el navegador la borra
    public String logout() {
        return base("").maxAge(0).build().toString();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path("/");
    }
}

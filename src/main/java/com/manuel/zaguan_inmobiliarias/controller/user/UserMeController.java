package com.manuel.zaguan_inmobiliarias.controller.user;

import com.manuel.zaguan_inmobiliarias.dto.request.user.UserPasswordRequest;
import com.manuel.zaguan_inmobiliarias.dto.request.user.UserUpdateRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.service.auth.AuthCookieService;
import com.manuel.zaguan_inmobiliarias.service.jwt.JwtService;
import com.manuel.zaguan_inmobiliarias.service.user.UserFinderService;
import com.manuel.zaguan_inmobiliarias.service.user.UserPasswordUpdaterService;
import com.manuel.zaguan_inmobiliarias.service.user.UserUpdaterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

//La cuenta del que esta logueado: el usuario sale del token, no de la URL.
//Lo puede usar cualquiera logueado, tambien un ADMIN, que no es de ninguna inmobiliaria
@Tag(name = "Usuarios", description = "Usuarios de cada inmobiliaria y la cuenta propia")
@RestController
@RequestMapping("/api/users/me")
@AllArgsConstructor
public class UserMeController {
    private final UserFinderService userFinderService;
    private final UserUpdaterService userUpdaterService;
    private final UserPasswordUpdaterService userPasswordUpdaterService;
    private final JwtService jwtService;
    private final AuthCookieService authCookieService;

    @Operation(summary = "Ver mi cuenta")
    @GetMapping
    public ResponseEntity<UserResponse> get(){
        return ResponseEntity.ok(userFinderService.findMe());
    }

    @Operation(summary = "Actualizar mi cuenta")
    @PutMapping
    public ResponseEntity<UserResponse> put(@Valid @RequestBody UserUpdateRequest userUpdateRequest){
        return ResponseEntity.ok(userUpdaterService.updateMe(userUpdateRequest));
    }

    //Cambiar la contraseña corta todas las sesiones, tambien esta: se le manda una cookie nueva
    //para que siga logueado aca. Las demas (otra compu, alguien que le robo la sesion) quedan afuera.
    //"Recordarme" sale del token actual, asi la cookie nueva dura lo mismo que la anterior
    @Operation(summary = "Cambiar mi contraseña")
    @PatchMapping("/password")
    public ResponseEntity<Void> updatePassword(@Valid @RequestBody UserPasswordRequest userPasswordRequest,
                                               @CookieValue(AuthCookieService.NAME) String currentToken){
        User user = userPasswordUpdaterService.updateMyPassword(userPasswordRequest);
        String newToken = jwtService.generateToken(user, jwtService.getRememberFromToken(currentToken));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE,
                        authCookieService.login(newToken, jwtService.getRememberFromToken(currentToken)))
                .build();
    }
}

package com.manuel.zaguan_inmobiliarias.controller.auth.user;

import com.manuel.zaguan_inmobiliarias.dto.request.auth.user.AuthUserLoginRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
import com.manuel.zaguan_inmobiliarias.mapper.user.UserMapper;
import com.manuel.zaguan_inmobiliarias.service.auth.AuthCookieService;
import com.manuel.zaguan_inmobiliarias.service.auth.user.AuthUserLoginService;
import com.manuel.zaguan_inmobiliarias.service.jwt.JwtService;
import com.manuel.zaguan_inmobiliarias.service.user.UserFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación", description = "Login, logout, registro y recuperación de contraseña")
@SecurityRequirements() //Publico: sin candado en Swagger
@RestController
@RequestMapping("/api/auth/login")
@AllArgsConstructor
public class AuthUserLoginController {
    private final AuthUserLoginService authUserLoginService;
    private final JwtService jwtService;
    private final UserFinderService userFinderService;
    private final UserMapper userMapper;
    private final AuthCookieService authCookieService;

    @Operation(summary = "Iniciar sesión")
    @PostMapping()
    public ResponseEntity<UserResponse> login(@Valid @RequestBody AuthUserLoginRequest loginRequest,
                                              HttpServletResponse response) {
        String token = authUserLoginService.login(loginRequest);
        response.addHeader(HttpHeaders.SET_COOKIE,
                authCookieService.login(token, Boolean.TRUE.equals(loginRequest.getRemember())));

        //El usuario completo y no solo lo que trae el token: asi el front recibe agencyId y el
        //logo de la inmobiliaria (agencyIconUrl) apenas se loguea
        Long userId = jwtService.getUserIdFromToken(token);
        UserResponse userResponse = userMapper.toResponse(userFinderService.find(userId));
        return ResponseEntity.ok(userResponse);
    }

}


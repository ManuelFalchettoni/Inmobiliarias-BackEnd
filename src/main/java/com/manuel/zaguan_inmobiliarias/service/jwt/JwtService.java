package com.manuel.zaguan_inmobiliarias.service.jwt;

import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.user.UserRol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

@Service
public class JwtService {
    //HS256 pide una clave de al menos 256 bits
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final Long expiration;

    //La clave se valida al arrancar: con menos de 32 bytes JJWT tira WeakKeyException recien al
    //firmar, y la app levantaba bien pero cada login daba 500
    public JwtService(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration}") Long expiration) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES
                    + " bytes long, it has " + secretBytes.length);
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.expiration = expiration;
    }

    private Key getKey() { return key;}

    //tokenVersion: el token sirve mientras coincida con el del usuario (lo revisa JwtFilter). Cambiar
    //la contraseña lo sube y deja sin efecto los tokens anteriores.
    //remember: si el login fue con "recordarme", para que la cookie nueva que se arma al cambiar la
    //contraseña dure lo mismo que la anterior
    public String generateToken(User user, boolean remember){
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRol().name())
                .claim("userId", user.getId())
                .claim("username", user.getName())
                .claim("ver", user.getTokenVersion())
                .claim("rem", remember)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getKey())
                .compact();
    }

    private Claims getClaims(String token){
        return Jwts.parser()
                .verifyWith((SecretKey) getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public UserResponse getUserResponse(String token){
        Long userId = getUserIdFromToken(token);
        String username = getUsernameFromToken(token);
        String email = getEmailFromToken(token);
        String role = getRoleFromToken(token).name();
        return new UserResponse(userId, username, email, role);
    }

    public String getUsernameFromToken(String token){return  getClaims(token).get("username", String.class);}
    public String getEmailFromToken(String token){
        return getClaims(token).getSubject();
    }
    public UserRol getRoleFromToken(String token){
        String rol = getClaims(token).get("role", String.class);
        return UserRol.valueOf(rol);
    }
    public Long getUserIdFromToken(String token){
        return getClaims(token).get("userId",Long.class);
    }

    //Los tokens de antes de que existiera "ver" cuentan como version 0, la de todos los usuarios
    //que nunca cambiaron la contraseña: asi el deploy no desloguea a nadie
    public int getTokenVersionFromToken(String token){
        Integer version = getClaims(token).get("ver", Integer.class);
        return version == null ? 0 : version;
    }

    public boolean getRememberFromToken(String token){
        return Boolean.TRUE.equals(getClaims(token).get("rem", Boolean.class));
    }

    public boolean isTokenValid (String token){
        try{
            Jwts.parser().verifyWith((SecretKey) getKey()).build().parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}


package com.manuel.zaguan_inmobiliarias.service.jwt;

import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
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

    public String generateToken (String email, UserRol userRol, Long userId, String username){
        return Jwts.builder()
                .subject(email)
                .claim("role", userRol.name())
                .claim("userId", userId)
                .claim("username", username)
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
    public boolean isTokenValid (String token){
        try{
            Jwts.parser().verifyWith((SecretKey) getKey()).build().parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}


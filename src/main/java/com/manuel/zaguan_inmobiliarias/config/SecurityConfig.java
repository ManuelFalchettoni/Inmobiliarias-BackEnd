package com.manuel.zaguan_inmobiliarias.config;

import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.jwt.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    //Todo pide login salvo /api/auth (login y registro). El JwtFilter lee la cookie y carga el
    //usuario; lo que ve cada uno dentro de su inmobiliaria lo decide AgencyScopeService
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService,
                                           JpaUserRepository jpaUserRepository,
                                           @Value("${app.rate-limit.login.max-attempts}") int loginMax,
                                           @Value("${app.rate-limit.login.window}") Duration loginWindow,
                                           @Value("${app.rate-limit.password-forgot.max-attempts}") int forgotMax,
                                           @Value("${app.rate-limit.password-forgot.window}") Duration forgotWindow,
                                           @Value("${app.rate-limit.register.max-attempts}") int registerMax,
                                           @Value("${app.rate-limit.register.window}") Duration registerWindow,
                                           @Value("${app.rate-limit.agency-signup.max-attempts}") int agencySignupMax,
                                           @Value("${app.rate-limit.agency-signup.window}") Duration agencySignupWindow)
            throws Exception {
        RateLimitFilter rateLimitFilter = new RateLimitFilter(
                new RateLimitFilter.Limit("/api/auth/login", loginMax, loginWindow),
                new RateLimitFilter.Limit("/api/auth/password/forgot", forgotMax, forgotWindow),
                new RateLimitFilter.Limit("/api/auth/register", registerMax, registerWindow),
                //Solo cuentan las solicitudes que mandaron el mail: un 400 por un dato mal cargado no gasta intentos
                new RateLimitFilter.Limit("/api/agency-signup-requests", agencySignupMax, agencySignupWindow, true));

        http
                //Sin esto el bean de abajo no se usa: el filtro de CORS es parte de la cadena
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //Despues de CORS: si va antes, el 429 sale sin headers de CORS y el navegador lo
                //muestra como error de red en vez de 429
                .addFilterAfter(rateLimitFilter, CorsFilter.class)
                .addFilterBefore(new JwtFilter(jwtService, jpaUserRepository), UsernamePasswordAuthenticationFilter.class)
                //Sin login, 401. Sin esto Spring devuelve 403, que es para "logueado pero sin permiso"
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        //error: adonde Spring manda las excepciones no previstas; sin esto salian como 401
                        .requestMatchers("/api/auth/**", "/error").permitAll()
                        //El health check lo consulta la plataforma, sin login. Solo dice UP o DOWN
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        //Swagger: la pagina y el JSON que lee. En prod esta apagado (application-prod)
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        //El alta de una inmobiliaria desde la web (todavia no tiene usuario) y las paginas del
                        //link que le llega a Zaguan para verificarla: ahi la credencial es el token del link
                        .requestMatchers(HttpMethod.POST, "/api/agency-signup-requests",
                                "/api/agency-signup-requests/approve", "/api/agency-signup-requests/deny").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/agency-signup-requests/review").permitAll()
                        //Dar de alta, de baja, restaurar o listar inmobiliarias: solo el admin
                        .requestMatchers(HttpMethod.GET, "/api/agencies").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/agencies").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/agencies/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/agencies/*/restore").hasRole("ADMIN")
                        //La cuenta propia: cualquiera logueado
                        .requestMatchers("/api/users/me", "/api/users/me/**").authenticated()
                        //Manejar usuarios ajenos y los datos o el logo de la inmobiliaria: la inmobiliaria o
                        //el admin. Un agente solo ve usuarios; si no, podria crearse un AGENCY o dar de baja
                        //al dueño. Van despues de /api/users/me: las reglas se leen en orden y "me" tambien
                        //entra en /api/users/*
                        .requestMatchers(HttpMethod.POST, "/api/users").hasAnyRole("ADMIN", "AGENCY")
                        .requestMatchers(HttpMethod.PUT, "/api/users/*").hasAnyRole("ADMIN", "AGENCY")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/*").hasAnyRole("ADMIN", "AGENCY")
                        .requestMatchers(HttpMethod.PATCH, "/api/users/*/restore", "/api/users/*/password").hasAnyRole("ADMIN", "AGENCY")
                        .requestMatchers(HttpMethod.PUT, "/api/agencies/*", "/api/agencies/*/icon").hasAnyRole("ADMIN", "AGENCY")
                        .requestMatchers(HttpMethod.DELETE, "/api/agencies/*/icon").hasAnyRole("ADMIN", "AGENCY")
                        //Cambiar el codigo de registro: un agente lo ve (GET /api/agencies/{id}) pero no lo cambia
                        .requestMatchers(HttpMethod.PATCH, "/api/agencies/*/registration-code").hasAnyRole("ADMIN", "AGENCY")
                        .anyRequest().hasAnyRole("ADMIN", "AGENCY", "AGENT"));

        return http.build();
    }

    //Permisos para el front, que corre en otro puerto. Sin esto el navegador corta cualquier
    //llamada a la API, aunque la API este abierta.
    //Los origenes salen de cors.allowed-origins, que tiene los de local por defecto
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${cors.allowed-origins}") List<String> allowedOrigins) {

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        //Con credenciales: el login manda el token en una cookie, y sin esto el navegador no la
        //guarda ni la reenvia a otro puerto. Por eso los origenes van con nombre y nunca "*".
        //El front tiene que llamar con credentials: "include" (fetch) o withCredentials (axios)
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

}

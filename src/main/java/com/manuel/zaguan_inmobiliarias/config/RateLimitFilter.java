package com.manuel.zaguan_inmobiliarias.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

//Limita por IP los endpoints publicos que se pueden abusar: probar contraseñas en el login,
//mandar mails con "olvide mi contraseña" y crear cuentas. Pasado el limite responde 429 con
//Retry-After hasta que termina la ventana.
//Sin @Component por lo mismo que JwtFilter: lo crea SecurityConfig y lo mete despues del filtro
//de CORS, asi el 429 sale con los headers de CORS y el front lo puede leer.
//Los contadores viven en memoria: con una sola instancia alcanza; con varias, cada una cuenta
//por su lado (el limite real se multiplica por la cantidad de instancias)
public class RateLimitFilter extends OncePerRequestFilter {

    //Cuantos intentos por IP entran en cada ventana.
    //onlySuccessful: cuentan solo los que salieron bien (2xx). En el login cuentan todos, porque lo
    //que se frena es probar contraseñas; en un formulario que manda un mail cuentan solo los mails
    //mandados, asi un 400 por un dato mal cargado no gasta intentos
    public record Limit(String path, int maxAttempts, Duration window, boolean onlySuccessful) {
        public Limit(String path, int maxAttempts, Duration window) {
            this(path, maxAttempts, window, false);
        }
    }

    private record Window(long startMillis, int count) {}

    private final Map<String, Limit> limitsByPath;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private long lastSweepMillis = System.currentTimeMillis();

    public RateLimitFilter(Limit... limits) {
        this.limitsByPath = new ConcurrentHashMap<>();
        for (Limit limit : limits) limitsByPath.put(limit.path(), limit);
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !limitsByPath.containsKey(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws IOException, ServletException {
        Limit limit = limitsByPath.get(request.getRequestURI());
        long now = System.currentTimeMillis();
        long windowMillis = limit.window().toMillis();
        sweep(now);

        //getRemoteAddr y no X-Forwarded-For: ese header lo escribe cualquiera. Detras de un proxy,
        //server.forward-headers-strategy=native hace que getRemoteAddr ya sea la IP del cliente
        String key = limit.path() + "|" + request.getRemoteAddr();
        //compute es atomico por clave: dos requests a la vez no cuentan como uno
        Window window = windows.compute(key, (k, w) ->
                w == null || now - w.startMillis() >= windowMillis
                        ? new Window(now, 1)
                        : new Window(w.startMillis(), w.count() + 1));

        if (window.count() > limit.maxAttempts()) {
            long retryAfterSeconds = Math.max(1, (window.startMillis() + windowMillis - now + 999) / 1000);
            reject(request, response, retryAfterSeconds);
            return;
        }

        //Se cuenta antes de atender y se devuelve despues si fallo: si se contara recien al final,
        //varios requests al mismo tiempo pasarian todos antes de que se sume ninguno
        boolean successful = false;
        try {
            filterChain.doFilter(request, response);
            successful = response.getStatus() < 400;
        } finally {
            if (limit.onlySuccessful() && !successful) {
                windows.computeIfPresent(key, (k, w) -> w.startMillis() == window.startMillis() && w.count() > 0
                        ? new Window(w.startMillis(), w.count() - 1)
                        : w);
            }
        }
    }

    //Mismo formato que ApiErrorResponse, el de GlobalExceptionHandler. A mano porque los filtros
    //corren antes de Spring MVC y el @RestControllerAdvice no los ve
    private void reject(HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("""
                {"timestamp":"%s","status":429,"error":"Too Many Requests","message":"Too many attempts, try again in %d seconds","path":"%s"}"""
                .formatted(LocalDateTime.now(), retryAfterSeconds, request.getRequestURI()));
    }

    //Cada minuto borra las ventanas vencidas, asi el mapa no crece con cada IP que pasa
    private void sweep(long now) {
        if (now - lastSweepMillis < 60_000) return;
        lastSweepMillis = now;
        windows.entrySet().removeIf(e -> {
            Limit limit = limitsByPath.get(e.getKey().substring(0, e.getKey().indexOf('|')));
            return now - e.getValue().startMillis() >= limit.window().toMillis();
        });
    }
}

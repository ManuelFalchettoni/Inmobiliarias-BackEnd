package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.agency.AgencySignupRequest;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencySignupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

//Publico, sin login: lo usa el formulario "quiero una cuenta" de la web.
//Crea la inmobiliaria (PENDING) y su usuario AGENCY, y le manda a Zaguan el mail para verificarla.
//204 si se creo y el mail salio; 400 si faltan datos; 409 si un dato unico ya esta registrado;
//429 si la IP ya hizo demasiadas (RateLimitFilter);
//503 si el mail no salio (AgencySignupNotSentException): en ese caso no se guarda nada
@Tag(name = "Alta de agencias", description = "Solicitudes de alta desde la web y su verificación por mail")
@SecurityRequirements() //Publico: sin candado en Swagger
@RestController
@RequestMapping("/api/agency-signup-requests")
@AllArgsConstructor
public class AgencySignupRequestController {
    private final AgencySignupService agencySignupService;

    @Operation(summary = "Solicitar el alta de una inmobiliaria")
    @PostMapping
    public ResponseEntity<Void> send(@Valid @RequestBody AgencySignupRequest request) {
        agencySignupService.signup(request);
        return ResponseEntity.noContent().build();
    }
}

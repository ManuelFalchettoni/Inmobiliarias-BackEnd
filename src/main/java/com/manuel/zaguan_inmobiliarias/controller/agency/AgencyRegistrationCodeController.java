package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.dto.response.agency.AgencyResponse;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencyRegistrationCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Agencias", description = "Inmobiliarias: datos, logo y código de registro")
@RestController
@AllArgsConstructor
@RequestMapping("/api/agencies/{id}/registration-code")
public class AgencyRegistrationCodeController {
    private final AgencyRegistrationCodeService agencyRegistrationCodeService;

    @Operation(summary = "Regenerar el código de registro")
    @PatchMapping
    public ResponseEntity<AgencyResponse> regenerate(@PathVariable Long id) {
        return ResponseEntity.ok(agencyRegistrationCodeService.regenerate(id));
    }
}

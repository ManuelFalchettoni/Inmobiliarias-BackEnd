package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.agency.AgencyUpdateRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.agency.AgencyResponse;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencyUpdaterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Agencias", description = "Inmobiliarias: datos, logo y código de registro")
@RestController
@AllArgsConstructor
@RequestMapping("/api/agencies")
public class AgencyUpdaterController {
    private final AgencyUpdaterService agencyUpdaterService;

    @Operation(summary = "Actualizar agencia")
    @PutMapping("/{id}")
    public ResponseEntity<AgencyResponse> put (@PathVariable Long id,
                                               @Valid @RequestBody AgencyUpdateRequest agencyUpdateRequest){
       AgencyResponse agencyResponse = agencyUpdaterService.update(id, agencyUpdateRequest);

       return ResponseEntity.ok(agencyResponse);
    }
}

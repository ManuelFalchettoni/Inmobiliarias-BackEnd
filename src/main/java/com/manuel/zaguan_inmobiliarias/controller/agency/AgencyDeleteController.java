package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.service.agency.AgencyDeleterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Agencias", description = "Inmobiliarias: datos, logo y código de registro")
@RestController
@AllArgsConstructor
@RequestMapping("/api/agencies")
public class AgencyDeleteController {
    private final AgencyDeleterService agencyDeleterService;

    @Operation(summary = "Dar de baja una agencia")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id){
        agencyDeleterService.delete(id);

        return ResponseEntity.noContent().build();
    }
}

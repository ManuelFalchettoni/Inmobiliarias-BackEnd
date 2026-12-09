package com.manuel.zaguan_inmobiliarias.controller.property.owner;

import com.manuel.zaguan_inmobiliarias.dto.response.property.owner.PropertyOwnerResponse;
import com.manuel.zaguan_inmobiliarias.service.property.owner.PropertyOwnerFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import com.manuel.zaguan_inmobiliarias.util.PageRequests;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Propietarios", description = "Qué personas son dueñas de qué propiedad")
@RestController
@RequestMapping("/api/property_owners")
@AllArgsConstructor
public class PropertyOwnerFinderController {
    private final PropertyOwnerFinderService propertyOwnerFinderService;

    @Operation(summary = "Obtener propietario por id")
    @GetMapping("/{id}")
    public ResponseEntity<PropertyOwnerResponse> findById(@PathVariable Long id){
        PropertyOwnerResponse propertyOwnerResponse = propertyOwnerFinderService.findById(id);

        return ResponseEntity.ok(propertyOwnerResponse);
    }

    @Operation(summary = "Listar propietarios")
    @GetMapping
    public ResponseEntity<Page<PropertyOwnerResponse>> findAll(@RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "5") int size){
        Pageable pageable = PageRequests.of(page, size);
        Page<PropertyOwnerResponse> propertyOwnerResponses = propertyOwnerFinderService.findAll(pageable);

        return ResponseEntity.ok(propertyOwnerResponses);
    }
}

package com.manuel.zaguan_inmobiliarias.controller.property;

import com.manuel.zaguan_inmobiliarias.service.property.PropertyDeleteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Propiedades", description = "Alta, búsqueda, archivo y baja de propiedades")
@RestController
@RequestMapping("/api/properties")
public class PropertyDeleteController {
    private final PropertyDeleteService propertyDeleteService;

    public PropertyDeleteController(PropertyDeleteService propertyDeleteService){
        this.propertyDeleteService = propertyDeleteService;
    }

    @Operation(summary = "Dar de baja una propiedad")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id){
        propertyDeleteService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

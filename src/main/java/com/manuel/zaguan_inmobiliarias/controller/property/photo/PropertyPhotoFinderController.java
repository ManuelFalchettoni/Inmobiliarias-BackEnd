package com.manuel.zaguan_inmobiliarias.controller.property.photo;

import com.manuel.zaguan_inmobiliarias.dto.response.property.photo.PropertyPhotoResponse;
import com.manuel.zaguan_inmobiliarias.service.property.photo.PropertyPhotoFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Fotos de propiedades", description = "Fotos de cada propiedad, guardadas en MinIO")
@RestController
@RequestMapping("/api/properties/{propertyId}/photos")
public class PropertyPhotoFinderController {

    private final PropertyPhotoFinderService propertyPhotoFinderService;

    public PropertyPhotoFinderController(PropertyPhotoFinderService propertyPhotoFinderService){
        this.propertyPhotoFinderService = propertyPhotoFinderService;
    }

    @Operation(summary = "Listar fotos de una propiedad")
    @GetMapping
    public ResponseEntity<List<PropertyPhotoResponse>> findByProperty(@PathVariable Long propertyId){
        return ResponseEntity.ok(propertyPhotoFinderService.findByProperty(propertyId));
    }

    @Operation(summary = "Obtener foto por id")
    @GetMapping("/{photoId}")
    public ResponseEntity<PropertyPhotoResponse> findById(@PathVariable Long propertyId,
                                                          @PathVariable Long photoId){
        return ResponseEntity.ok(propertyPhotoFinderService.findById(propertyId, photoId));
    }
}

package com.manuel.zaguan_inmobiliarias.controller.crm;

import com.manuel.zaguan_inmobiliarias.dto.response.crm.CrmAlertResponse;
import com.manuel.zaguan_inmobiliarias.service.crm.CrmAlertFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Alertas CRM", description = "Recordatorios sobre los leads y la agenda de cada agente")
@RestController
@RequestMapping("/api/crm_properties/{crmPropertyId}/alerts")
@AllArgsConstructor
public class CrmAlertFinderController {
    private final CrmAlertFinderService crmAlertFinderService;

    @Operation(summary = "Listar alertas de un lead")
    @GetMapping
    public ResponseEntity<List<CrmAlertResponse>> findByCrmProperty(@PathVariable Long crmPropertyId){
        return ResponseEntity.ok(crmAlertFinderService.findByCrmProperty(crmPropertyId));
    }

    @Operation(summary = "Obtener alerta por id")
    @GetMapping("/{alertId}")
    public ResponseEntity<CrmAlertResponse> findById(@PathVariable Long crmPropertyId,
                                                     @PathVariable Long alertId){
        return ResponseEntity.ok(crmAlertFinderService.findById(crmPropertyId, alertId));
    }
}

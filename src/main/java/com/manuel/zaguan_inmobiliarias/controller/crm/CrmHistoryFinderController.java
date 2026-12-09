package com.manuel.zaguan_inmobiliarias.controller.crm;

import com.manuel.zaguan_inmobiliarias.dto.response.crm.CrmHistoryResponse;
import com.manuel.zaguan_inmobiliarias.service.crm.CrmHistoryFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "CRM", description = "Leads: interés de una persona en una propiedad y su historial")
@RestController
@RequestMapping("/api/crm_properties/{crmPropertyId}/history")
@AllArgsConstructor
public class CrmHistoryFinderController {
    private final CrmHistoryFinderService crmHistoryFinderService;

    @Operation(summary = "Historial de un lead")
    @GetMapping
    public ResponseEntity<List<CrmHistoryResponse>> findByCrmProperty(@PathVariable Long crmPropertyId){
        return ResponseEntity.ok(crmHistoryFinderService.findByCrmProperty(crmPropertyId));
    }

    @Operation(summary = "Obtener evento del historial por id")
    @GetMapping("/{historyId}")
    public ResponseEntity<CrmHistoryResponse> findById(@PathVariable Long crmPropertyId,
                                                       @PathVariable Long historyId){
        return ResponseEntity.ok(crmHistoryFinderService.findById(crmPropertyId, historyId));
    }
}

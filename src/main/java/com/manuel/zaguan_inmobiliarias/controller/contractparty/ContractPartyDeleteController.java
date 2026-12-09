package com.manuel.zaguan_inmobiliarias.controller.contractparty;

import com.manuel.zaguan_inmobiliarias.service.contractparty.ContractPartyDeleterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Partes de contrato", description = "Quién participa de cada contrato y con qué rol")
@RestController
@RequestMapping("/api/contract_parties")
@AllArgsConstructor
public class ContractPartyDeleteController {
    private final ContractPartyDeleterService contractPartyDeleterService;

    @Operation(summary = "Quitar una parte de un contrato")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id){
        contractPartyDeleterService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

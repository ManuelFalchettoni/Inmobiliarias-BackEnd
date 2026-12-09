package com.manuel.zaguan_inmobiliarias.controller.contractparty;

import com.manuel.zaguan_inmobiliarias.dto.response.contractparty.ContractPartyResponse;
import com.manuel.zaguan_inmobiliarias.service.contractparty.ContractPartyFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import com.manuel.zaguan_inmobiliarias.util.PageRequests;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Partes de contrato", description = "Quién participa de cada contrato y con qué rol")
@RestController
@RequestMapping("/api/contract_parties")
@AllArgsConstructor
public class ContractPartyFinderController {
    private final ContractPartyFinderService contractPartyFinderService;

    @Operation(summary = "Obtener parte de contrato por id")
    @GetMapping("/{id}")
    public ResponseEntity<ContractPartyResponse> findById(@PathVariable Long id){
        ContractPartyResponse contractPartyResponse = contractPartyFinderService.findById(id);

        return ResponseEntity.ok(contractPartyResponse);
    }

    @Operation(summary = "Listar partes de contrato")
    @GetMapping
    public ResponseEntity<Page<ContractPartyResponse>> findAll(@RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "5") int size){
        Pageable pageable = PageRequests.of(page, size);
        Page<ContractPartyResponse> contractPartyResponses = contractPartyFinderService.findAll(pageable);

        return ResponseEntity.ok(contractPartyResponses);
    }
}

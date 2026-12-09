package com.manuel.zaguan_inmobiliarias.controller.contractparty;

import com.manuel.zaguan_inmobiliarias.dto.request.contractparty.ContractPartyRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.contractparty.ContractPartyResponse;
import com.manuel.zaguan_inmobiliarias.service.contractparty.ContractPartyCreatorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Partes de contrato", description = "Quién participa de cada contrato y con qué rol")
@RestController
@RequestMapping("/api/contract_parties")
@AllArgsConstructor
public class ContractPartyCreatorController {
    private final ContractPartyCreatorService contractPartyCreatorService;

    @Operation(summary = "Agregar una parte a un contrato")
    @PostMapping
    public ResponseEntity<ContractPartyResponse> create(@Valid @RequestBody ContractPartyRequest contractPartyRequest){
        ContractPartyResponse contractPartyResponse = contractPartyCreatorService.create(contractPartyRequest);

        return ResponseEntity.status(HttpStatus.CREATED).body(contractPartyResponse);
    }
}

package com.manuel.zaguan_inmobiliarias.controller.property.contract;

import com.manuel.zaguan_inmobiliarias.dto.response.property.contract.PropertyContractResponse;
import com.manuel.zaguan_inmobiliarias.enums.Currency;
import com.manuel.zaguan_inmobiliarias.enums.property.contract.ContractStatus;
import com.manuel.zaguan_inmobiliarias.enums.property.contract.ContractType;
import com.manuel.zaguan_inmobiliarias.exception.property.InvalidSearchFilterException;
import com.manuel.zaguan_inmobiliarias.service.property.contract.PropertyContractFinderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import com.manuel.zaguan_inmobiliarias.util.PageRequests;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Tag(name = "Contratos", description = "Contratos de venta o alquiler")
@RestController
@AllArgsConstructor
@RequestMapping("/api/property_contracts")
public class PropertyContractFinderController {
    private final PropertyContractFinderService propertyContractFinderService;

    @Operation(summary = "Obtener contrato por id")
    @GetMapping("/{id}")
    public ResponseEntity<PropertyContractResponse> findById(@PathVariable Long id){
        PropertyContractResponse propertyContractResponse = propertyContractFinderService.findById(id);

        return ResponseEntity.ok(propertyContractResponse);
    }

    @Operation(summary = "Listar contratos")
    @GetMapping
    public ResponseEntity<Page<PropertyContractResponse>> findAll(@RequestParam(defaultValue = "0") int page,
                                                                  @RequestParam(defaultValue = "5") int size){
        Pageable pageable = PageRequests.of(page, size);
        Page<PropertyContractResponse> propertyContractsResponse = propertyContractFinderService.findAll(pageable);

        return ResponseEntity.ok(propertyContractsResponse);
    }

    //Todos los filtros son opcionales. agencyId lo respeta solo el admin: una inmobiliaria busca
    //siempre en sus contratos. Las fechas van como 2026-12-31 y los enums con el nombre de la
    //constante. Ejemplo, los que vencen este año: /api/property_contracts/search?endFrom=2026-01-01&endTo=2026-12-31
    //orden: inicio (el mas nuevo primero) o vencimiento (el que vence antes primero, las ventas
    //sin endDate al final). Lista cerrada y no un sort libre: un campo que no existe seria un 500
    @Operation(summary = "Buscar contratos con filtros")
    @GetMapping("/search")
    public ResponseEntity<Page<PropertyContractResponse>> search(
            @RequestParam(required = false) Long agencyId,
            @RequestParam(required = false) Long propertyId,
            @RequestParam(required = false) ContractType type,
            @RequestParam(required = false) ContractStatus status,
            @RequestParam(required = false) Currency currency,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endTo,
            @RequestParam(defaultValue = "inicio") String orden,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size){
        Sort sort;
        if (orden.equals("inicio")) {
            sort = Sort.by(Sort.Direction.DESC, "startDate");
        } else if (orden.equals("vencimiento")) {
            sort = Sort.by(Sort.Order.asc("endDate").nullsLast());
        } else {
            throw new InvalidSearchFilterException("Invalid orden: " + orden + ". Allowed values: inicio, vencimiento");
        }
        Pageable pageable = PageRequests.of(page, size, sort);

        Page<PropertyContractResponse> propertyContractsResponse = propertyContractFinderService.search(agencyId,
                propertyId, type, status, currency, minAmount, maxAmount, startFrom, startTo, endFrom, endTo, pageable);

        return ResponseEntity.ok(propertyContractsResponse);
    }
}

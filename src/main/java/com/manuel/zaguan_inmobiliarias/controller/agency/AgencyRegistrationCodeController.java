package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.dto.response.agency.AgencyResponse;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencyRegistrationCodeService;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@AllArgsConstructor
@RequestMapping("/api/agencies/{id}/registration-code")
public class AgencyRegistrationCodeController {
    private final AgencyRegistrationCodeService agencyRegistrationCodeService;

    @PatchMapping
    public ResponseEntity<AgencyResponse> regenerate(@PathVariable Long id) {
        return ResponseEntity.ok(agencyRegistrationCodeService.regenerate(id));
    }
}

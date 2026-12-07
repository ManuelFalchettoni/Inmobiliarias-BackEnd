package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.dto.response.agency.AgencyResponse;
import com.manuel.zaguan_inmobiliarias.entity.agency.Agency;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencyNotFoundException;
import com.manuel.zaguan_inmobiliarias.mapper.agency.AgencyMapper;
import com.manuel.zaguan_inmobiliarias.repository.agency.JpaAgencyRepository;
import com.manuel.zaguan_inmobiliarias.service.auth.AgencyScopeService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

//Cambia el codigo de registro, por si se filtro: el viejo deja de servir. Las cuentas ya
//creadas con el viejo no se tocan
@Service
@AllArgsConstructor
public class AgencyRegistrationCodeService {
    private final JpaAgencyRepository jpaAgencyRepository;
    private final AgencyMapper agencyMapper;
    private final AgencyScopeService agencyScopeService;

    @Transactional
    public AgencyResponse regenerate(Long id) {
        //Una inmobiliaria solo cambia el suyo
        if (!agencyScopeService.canAccess(id)) {
            throw new AgencyNotFoundException(id);
        }
        Agency agency = jpaAgencyRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new AgencyNotFoundException(id));

        String code;
        do {
            code = AgencyRegistrationCodes.generate();
        } while (jpaAgencyRepository.existsByRegistrationCode(code));
        agency.setRegistrationCode(code);

        //updatedAt lo pone @UpdateTimestamp al flushear: sin el flush la respuesta saldria con la fecha vieja
        return agencyMapper.toResponse(jpaAgencyRepository.saveAndFlush(agency));
    }
}

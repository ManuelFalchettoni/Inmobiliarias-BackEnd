package com.manuel.zaguan_inmobiliarias.service.crm;

import com.manuel.zaguan_inmobiliarias.dto.request.crm.CrmAlertRequest;
import com.manuel.zaguan_inmobiliarias.entity.crm.CrmAlert;
import com.manuel.zaguan_inmobiliarias.enums.crm.CrmAlertStatus;
import com.manuel.zaguan_inmobiliarias.mapper.crm.CrmAlertMapper;
import com.manuel.zaguan_inmobiliarias.repository.crm.JpaCrmAlertRepository;
import com.manuel.zaguan_inmobiliarias.service.auth.AgencyScopeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrmAlertUpdaterServiceTest {

    private static final LocalDateTime ALERT_DATE = LocalDateTime.of(2026, 11, 5, 10, 30);
    private static final LocalDateTime NOTIFIED_AT = LocalDateTime.of(2026, 11, 4, 10, 30);

    @Mock private JpaCrmAlertRepository jpaCrmAlertRepository;
    @Mock private AgencyScopeService agencyScopeService;

    private CrmAlertUpdaterService service;
    private CrmAlert alert;

    @BeforeEach
    void setUp() {
        service = new CrmAlertUpdaterService(jpaCrmAlertRepository, new CrmAlertMapper(), agencyScopeService);

        alert = new CrmAlert();
        alert.setId(1L);
        alert.setCrmPropertyId(5L);
        alert.setUserId(10L);
        alert.setMessage("Llamar");
        alert.setAlertDate(ALERT_DATE);
        alert.setStatus(CrmAlertStatus.PENDING);
        alert.setNotifiedAt(NOTIFIED_AT);

        when(agencyScopeService.canAccessCrmProperty(5L)).thenReturn(true);
        when(agencyScopeService.canAccessActiveUser(any())).thenReturn(true);
        when(jpaCrmAlertRepository.findByIdAndCrmPropertyId(1L, 5L)).thenReturn(Optional.of(alert));
        when(jpaCrmAlertRepository.saveAndFlush(alert)).thenReturn(alert);
    }

    @Test
    void changingDateResetsNotification() {
        service.update(5L, 1L, new CrmAlertRequest(10L, "Llamar", ALERT_DATE.plusDays(1)));

        assertNull(alert.getNotifiedAt());
    }

    @Test
    void changingAgentResetsNotification() {
        service.update(5L, 1L, new CrmAlertRequest(20L, "Llamar", ALERT_DATE));

        assertNull(alert.getNotifiedAt());
    }

    @Test
    void changingOnlyMessageKeepsNotification() {
        service.update(5L, 1L, new CrmAlertRequest(10L, "Llamar por la tarde", ALERT_DATE));

        assertEquals(NOTIFIED_AT, alert.getNotifiedAt());
    }
}

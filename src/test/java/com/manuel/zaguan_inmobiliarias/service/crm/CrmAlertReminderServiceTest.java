package com.manuel.zaguan_inmobiliarias.service.crm;

import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.email.EmailResponse;
import com.manuel.zaguan_inmobiliarias.entity.crm.CrmAlert;
import com.manuel.zaguan_inmobiliarias.entity.crm.CrmProperty;
import com.manuel.zaguan_inmobiliarias.entity.emailtemplate.EmailTemplate;
import com.manuel.zaguan_inmobiliarias.entity.property.Property;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.emailtemplate.EmailTemplateKeysEnum;
import com.manuel.zaguan_inmobiliarias.repository.crm.JpaCrmAlertRepository;
import com.manuel.zaguan_inmobiliarias.repository.crm.JpaCrmPropertyRepository;
import com.manuel.zaguan_inmobiliarias.repository.emailtemplate.JpaEmailTemplateRepository;
import com.manuel.zaguan_inmobiliarias.repository.property.JpaPropertyRepository;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.email.EmailSenderService;
import com.manuel.zaguan_inmobiliarias.service.email.EmailVariableResolverService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrmAlertReminderServiceTest {

    @Mock private JpaCrmAlertRepository jpaCrmAlertRepository;
    @Mock private JpaCrmPropertyRepository jpaCrmPropertyRepository;
    @Mock private JpaPropertyRepository jpaPropertyRepository;
    @Mock private JpaUserRepository jpaUserRepository;
    @Mock private JpaEmailTemplateRepository jpaEmailTemplateRepository;
    @Mock private EmailSenderService emailSenderService;

    private CrmAlertReminderService service;

    @BeforeEach
    void setUp() {
        service = new CrmAlertReminderService(jpaCrmAlertRepository, jpaCrmPropertyRepository, jpaPropertyRepository,
                jpaUserRepository, jpaEmailTemplateRepository, emailSenderService, new EmailVariableResolverService());
        ReflectionTestUtils.setField(service, "reminderHours", 24);

        EmailTemplate template = new EmailTemplate();
        template.setSubject("Alerta de {{agentName}}");
        template.setBody("<p>{{message}} - {{alertDate}} - {{propertyAddress}}</p>");
        lenient().when(jpaEmailTemplateRepository.findByKey(EmailTemplateKeysEnum.CRM_ALERT_REMINDER))
                .thenReturn(Optional.of(template));
    }

    @Test
    void sendsReminderToAgentAndMarksAlertAsNotified() {
        CrmAlert alert = alert(1L, 10L);
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert));
        when(jpaUserRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(user()));
        mockPropertyAddress();
        when(emailSenderService.sendEmail(any())).thenReturn(response("SENT"));

        service.sendReminders();

        ArgumentCaptor<EmailRequest> email = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailSenderService).sendEmail(email.capture());
        assertEquals("martin@mail.com", email.getValue().to());
        assertEquals("Alerta de Martin", email.getValue().subject());
        assertEquals("<p>Llamar &lt;b&gt;ya&lt;/b&gt; - 05/11/2026 10:30 - Av. Siempre Viva 123</p>", email.getValue().body());
        assertTrue(email.getValue().isHtml());
        verify(jpaCrmAlertRepository).markNotified(eq(1L), any());
    }

    @Test
    void searchesOnlyWithinTheReminderWindow() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of());

        service.sendReminders();

        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> until = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(jpaCrmAlertRepository).findToNotify(now.capture(), until.capture());
        assertEquals(now.getValue().plusHours(24), until.getValue());
        verify(emailSenderService, never()).sendEmail(any());
    }

    @Test
    void doesNotMarkAlertWhenSendingFails() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert(1L, 10L)));
        when(jpaUserRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(user()));
        mockPropertyAddress();
        when(emailSenderService.sendEmail(any())).thenReturn(response("FAILED"));

        service.sendReminders();

        verify(jpaCrmAlertRepository, never()).markNotified(any(), any());
    }

    @Test
    void skipsInactiveAgent() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert(1L, 10L)));
        when(jpaUserRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.empty());

        service.sendReminders();

        verify(emailSenderService, never()).sendEmail(any());
        verify(jpaCrmAlertRepository, never()).markNotified(any(), any());
    }

    @Test
    void errorInOneAlertDoesNotStopTheOthers() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert(1L, 10L), alert(2L, 20L)));
        when(jpaUserRepository.findByIdAndActiveTrue(10L)).thenThrow(new IllegalStateException("boom"));
        when(jpaUserRepository.findByIdAndActiveTrue(20L)).thenReturn(Optional.of(user()));
        mockPropertyAddress();
        when(emailSenderService.sendEmail(any())).thenReturn(response("SENT"));

        service.sendReminders();

        verify(jpaCrmAlertRepository, never()).markNotified(eq(1L), any());
        verify(jpaCrmAlertRepository).markNotified(eq(2L), any());
    }

    @Test
    void sendsNothingWhenTemplateIsMissing() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert(1L, 10L)));
        when(jpaEmailTemplateRepository.findByKey(EmailTemplateKeysEnum.CRM_ALERT_REMINDER)).thenReturn(Optional.empty());

        service.sendReminders();

        verify(emailSenderService, never()).sendEmail(any());
    }

    @Test
    void stillSendsWhenLeadNoLongerExists() {
        when(jpaCrmAlertRepository.findToNotify(any(), any())).thenReturn(List.of(alert(1L, 10L)));
        when(jpaUserRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(user()));
        when(jpaCrmPropertyRepository.findById(5L)).thenReturn(Optional.empty());
        when(emailSenderService.sendEmail(any())).thenReturn(response("SENT"));

        service.sendReminders();

        verify(jpaCrmAlertRepository).markNotified(eq(1L), any());
    }

    private void mockPropertyAddress() {
        CrmProperty lead = new CrmProperty();
        lead.setPropertyId(7L);
        Property property = new Property();
        property.setAddress("Av. Siempre Viva 123");
        when(jpaCrmPropertyRepository.findById(5L)).thenReturn(Optional.of(lead));
        when(jpaPropertyRepository.findById(7L)).thenReturn(Optional.of(property));
    }

    private CrmAlert alert(Long id, Long userId) {
        CrmAlert alert = new CrmAlert();
        alert.setId(id);
        alert.setUserId(userId);
        alert.setCrmPropertyId(5L);
        alert.setMessage("Llamar <b>ya</b>");
        alert.setAlertDate(LocalDateTime.of(2026, 11, 5, 10, 30));
        return alert;
    }

    private User user() {
        User user = new User();
        user.setName("Martin");
        user.setEmail("martin@mail.com");
        return user;
    }

    private EmailResponse response(String status) {
        return new EmailResponse("id", "martin@mail.com", "subject", status, null, LocalDateTime.now());
    }
}

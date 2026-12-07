package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;
import com.manuel.zaguan_inmobiliarias.entity.agency.Agency;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.agency.AgencyStatus;
import com.manuel.zaguan_inmobiliarias.enums.emailtemplate.EmailTemplateKeysEnum;
import com.manuel.zaguan_inmobiliarias.enums.user.UserRol;
import com.manuel.zaguan_inmobiliarias.repository.agency.JpaAgencyRepository;
import com.manuel.zaguan_inmobiliarias.repository.auth.JpaPasswordResetTokenRepository;
import com.manuel.zaguan_inmobiliarias.repository.emailtemplate.JpaEmailTemplateRepository;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.email.EmailVariableResolverService;
import com.manuel.zaguan_inmobiliarias.util.SecureTokens;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

//Lo que hace Zaguan con el link del mail de AgencySignupService: ver los datos, aprobar o rechazar.
//El token es la unica credencial (el link llega solo a app.agency-signup.notify-to) y sirve una
//sola vez: aprobar o rechazar lo borra. Optional vacio = link invalido o ya usado
@Slf4j
@Service
public class AgencySignupReviewService {

    private final JpaAgencyRepository jpaAgencyRepository;
    private final JpaUserRepository jpaUserRepository;
    private final JpaPasswordResetTokenRepository jpaPasswordResetTokenRepository;
    private final JpaEmailTemplateRepository jpaEmailTemplateRepository;
    private final EmailVariableResolverService emailVariableResolverService;
    private final ApplicationEventPublisher eventPublisher;
    private final String frontendUrl;

    public AgencySignupReviewService(JpaAgencyRepository jpaAgencyRepository,
                                     JpaUserRepository jpaUserRepository,
                                     JpaPasswordResetTokenRepository jpaPasswordResetTokenRepository,
                                     JpaEmailTemplateRepository jpaEmailTemplateRepository,
                                     EmailVariableResolverService emailVariableResolverService,
                                     ApplicationEventPublisher eventPublisher,
                                     @Value("${app.frontend-url}") String frontendUrl) {
        this.jpaAgencyRepository = jpaAgencyRepository;
        this.jpaUserRepository = jpaUserRepository;
        this.jpaPasswordResetTokenRepository = jpaPasswordResetTokenRepository;
        this.jpaEmailTemplateRepository = jpaEmailTemplateRepository;
        this.emailVariableResolverService = emailVariableResolverService;
        this.eventPublisher = eventPublisher;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    //Los datos que esperan la decision, para la pagina del link
    @Transactional(readOnly = true)
    public Optional<PendingSignup> findPending(String token) {
        return findByToken(token).map(agency -> new PendingSignup(agency, ownerOf(agency)));
    }

    @Transactional
    public Optional<Agency> approve(String token) {
        Optional<Agency> found = findByToken(token);
        found.ifPresent(agency -> {
            agency.setStatus(AgencyStatus.VERIFY);
            agency.setSignupTokenHash(null);
            notifyAgency(agency, ownerOf(agency), EmailTemplateKeysEnum.AGENCY_SIGNUP_APPROVED);
            log.info("Inmobiliaria {} aprobada", agency.getId());
        });
        return found;
    }

    //Se borra todo y no queda como DENIED: asi el CUIT, el email y demas unicos quedan libres, y nadie
    //puede dejar trabado el CUIT de otro dandose de alta con el. No tiene nada colgado: sin aprobar
    //no pudo entrar, cargar propiedades ni sumar agentes (el codigo de registro solo se ve logueado)
    @Transactional
    public Optional<Agency> deny(String token) {
        Optional<Agency> found = findByToken(token);
        found.ifPresent(agency -> {
            User owner = ownerOf(agency);
            List<User> users = jpaUserRepository.findAllByAgencyId(agency.getId());
            users.forEach(u -> jpaPasswordResetTokenRepository.deleteAllByUserId(u.getId()));
            jpaUserRepository.deleteAll(users);
            jpaAgencyRepository.delete(agency);
            notifyAgency(agency, owner, EmailTemplateKeysEnum.AGENCY_SIGNUP_DENIED);
            log.info("Alta de la inmobiliaria {} ({}) rechazada y borrada", agency.getId(), agency.getCompanyName());
        });
        return found;
    }

    private Optional<Agency> findByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return jpaAgencyRepository.findBySignupTokenHash(SecureTokens.hash(token.trim()));
    }

    //El usuario AGENCY que se creo con el alta. Null si alguien lo toco a mano en la base
    private User ownerOf(Agency agency) {
        return jpaUserRepository.findAllByAgencyId(agency.getId()).stream()
                .filter(u -> u.getRol() == UserRol.AGENCY)
                .findFirst()
                .orElse(null);
    }

    //El mail sale despues del commit y en otro hilo (AgencySignupMailSender): si el SMTP falla, la
    //decision ya quedo tomada y la pagina no se traba esperando
    private void notifyAgency(Agency agency, User owner, EmailTemplateKeysEnum key) {
        jpaEmailTemplateRepository.findByKey(key).ifPresentOrElse(template -> {
            Map<String, String> variables = Map.of(
                    "contactName", owner != null ? owner.getName() : agency.getPublicName(),
                    "publicName", agency.getPublicName(),
                    "email", owner != null ? owner.getEmail() : agency.getEmail(),
                    "loginLink", frontendUrl);
            eventPublisher.publishEvent(new AgencySignupMailEvent(new EmailRequest(
                    agency.getEmail(),
                    null,
                    emailVariableResolverService.resolve(template.getSubject(), variables),
                    emailVariableResolverService.resolveHtml(template.getBody(), variables),
                    true)));
        }, () -> log.warn("No existe la plantilla {}, no se avisa a la inmobiliaria {}", key, agency.getId()));
    }

    public record PendingSignup(Agency agency, User owner) {
    }
}

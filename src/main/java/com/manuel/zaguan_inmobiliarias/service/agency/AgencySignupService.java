package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.agency.AgencyRequest;
import com.manuel.zaguan_inmobiliarias.dto.request.agency.AgencySignupRequest;
import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.email.EmailResponse;
import com.manuel.zaguan_inmobiliarias.entity.agency.Agency;
import com.manuel.zaguan_inmobiliarias.entity.emailtemplate.EmailTemplate;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.agency.AgencyStatus;
import com.manuel.zaguan_inmobiliarias.enums.emailtemplate.EmailTemplateKeysEnum;
import com.manuel.zaguan_inmobiliarias.enums.user.UserRol;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencySignupNotSentException;
import com.manuel.zaguan_inmobiliarias.exception.user.UserAlreadyExistsException;
import com.manuel.zaguan_inmobiliarias.mapper.agency.AgencyMapper;
import com.manuel.zaguan_inmobiliarias.repository.agency.JpaAgencyRepository;
import com.manuel.zaguan_inmobiliarias.repository.emailtemplate.JpaEmailTemplateRepository;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.email.EmailSenderService;
import com.manuel.zaguan_inmobiliarias.service.email.EmailVariableResolverService;
import com.manuel.zaguan_inmobiliarias.util.SecureTokens;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

//Una inmobiliaria se da de alta sola desde la web: se crean la inmobiliaria (PENDING) y su usuario
//AGENCY, y a Zaguan (app.agency-signup.notify-to) le llega un mail con los datos y un link para
//aprobarla o rechazarla (AgencySignupReviewService). Hasta que la aprueban, el usuario no puede
//entrar (AuthUserLoginService). El mail va con Reply-To de la inmobiliaria, asi se le contesta
//directo. Cuantas altas puede hacer cada IP lo limita RateLimitFilter
@Slf4j
@Service
public class AgencySignupService {

    private static final String STATUS_SENT = "SENT";

    private final JpaAgencyRepository jpaAgencyRepository;
    private final JpaUserRepository jpaUserRepository;
    private final AgencyCreatorService agencyCreatorService;
    private final AgencyMapper agencyMapper;
    private final PasswordEncoder passwordEncoder;
    private final JpaEmailTemplateRepository jpaEmailTemplateRepository;
    private final EmailSenderService emailSenderService;
    private final EmailVariableResolverService emailVariableResolverService;
    private final String notifyTo;
    private final String backendUrl;

    public AgencySignupService(JpaAgencyRepository jpaAgencyRepository,
                               JpaUserRepository jpaUserRepository,
                               AgencyCreatorService agencyCreatorService,
                               AgencyMapper agencyMapper,
                               PasswordEncoder passwordEncoder,
                               JpaEmailTemplateRepository jpaEmailTemplateRepository,
                               EmailSenderService emailSenderService,
                               EmailVariableResolverService emailVariableResolverService,
                               @Value("${app.agency-signup.notify-to}") String notifyTo,
                               @Value("${app.backend-url}") String backendUrl) {
        this.jpaAgencyRepository = jpaAgencyRepository;
        this.jpaUserRepository = jpaUserRepository;
        this.agencyCreatorService = agencyCreatorService;
        this.agencyMapper = agencyMapper;
        this.passwordEncoder = passwordEncoder;
        this.jpaEmailTemplateRepository = jpaEmailTemplateRepository;
        this.emailSenderService = emailSenderService;
        this.emailVariableResolverService = emailVariableResolverService;
        this.notifyTo = notifyTo;
        this.backendUrl = backendUrl.replaceAll("/+$", "");
    }

    //El mail sale dentro de la transaccion: si no sale, se tira AgencySignupNotSentException y no
    //queda nada guardado. Asi no hay inmobiliarias esperando una aprobacion que nadie va a ver
    @Transactional
    public void signup(AgencySignupRequest request) {
        EmailTemplate template = jpaEmailTemplateRepository.findByKey(EmailTemplateKeysEnum.AGENCY_SIGNUP_REVIEW)
                .orElseThrow(() -> {
                    log.warn("No existe la plantilla {}", EmailTemplateKeysEnum.AGENCY_SIGNUP_REVIEW);
                    return new AgencySignupNotSentException("The request could not be sent, try again later");
                });

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String phoneNumber = oneLine(request.phoneNumber());

        AgencyRequest agencyRequest = new AgencyRequest(
                oneLine(request.cuit()),
                oneLine(request.companyName()),
                oneLine(request.publicName()),
                email,
                phoneNumber,
                oneLine(request.address()),
                blankToNull(oneLine(request.webURL())),
                null,
                AgencyStatus.PENDING);

        //Los mismos 409 que el alta del admin y que el registro de usuarios
        agencyCreatorService.assertAvailable(agencyRequest);
        if (jpaUserRepository.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email already registered: " + email);
        }
        if (jpaUserRepository.existsByPhoneNumber(phoneNumber)) {
            throw new UserAlreadyExistsException("Phone number already registered: " + phoneNumber);
        }

        String token = SecureTokens.generate();
        Agency agency = agencyMapper.toEntity(agencyRequest);
        agency.setSignupTokenHash(SecureTokens.hash(token));
        agency = jpaAgencyRepository.save(agency);

        User owner = new User();
        owner.setName(oneLine(request.contactName()));
        owner.setEmail(email);
        owner.setPhoneNumber(phoneNumber);
        owner.setPassword(passwordEncoder.encode(request.password()));
        owner.setRol(UserRol.AGENCY);
        owner.setAgencyId(agency.getId());
        owner.setActive(true);
        jpaUserRepository.save(owner);

        //HashMap y no Map.of: los opcionales pueden venir null
        Map<String, String> variables = new HashMap<>();
        variables.put("contactName", owner.getName());
        variables.put("companyName", agency.getCompanyName());
        variables.put("publicName", agency.getPublicName());
        variables.put("cuit", agency.getCuit());
        variables.put("email", email);
        variables.put("phoneNumber", phoneNumber);
        variables.put("address", agency.getAddress());
        variables.put("webURL", orDash(agency.getWebURL()));
        variables.put("message", orDash(request.message() == null ? null : request.message().trim()));
        variables.put("reviewLink", reviewLink(token));

        //El asunto va con resolve y no resolveHtml: no es HTML. Los valores pasan por oneLine, asi un
        //salto de linea en el nombre no puede meter otro header en el mail
        EmailResponse response = emailSenderService.sendEmail(new EmailRequest(
                notifyTo,
                null,
                emailVariableResolverService.resolve(template.getSubject(), variables),
                emailVariableResolverService.resolveHtml(template.getBody(), variables),
                true,
                email));

        if (!STATUS_SENT.equals(response.status())) {
            throw new AgencySignupNotSentException("The request could not be sent, try again later");
        }
        log.info("Alta de la inmobiliaria {} ({}), espera la verificacion", agency.getId(), agency.getCompanyName());
    }

    private String reviewLink(String token) {
        return UriComponentsBuilder.fromUriString(backendUrl)
                .path("/api/agency-signup-requests/review")
                .queryParam("token", token)
                .toUriString();
    }

    private static String oneLine(String value) {
        return value == null ? null : value.replaceAll("[\\r\\n\\t]+", " ").trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}

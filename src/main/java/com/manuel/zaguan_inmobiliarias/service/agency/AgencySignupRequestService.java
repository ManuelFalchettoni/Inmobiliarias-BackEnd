package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.agency.AgencySignupRequest;
import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.email.EmailResponse;
import com.manuel.zaguan_inmobiliarias.entity.emailtemplate.EmailTemplate;
import com.manuel.zaguan_inmobiliarias.enums.emailtemplate.EmailTemplateKeysEnum;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencySignupNotSentException;
import com.manuel.zaguan_inmobiliarias.repository.emailtemplate.JpaEmailTemplateRepository;
import com.manuel.zaguan_inmobiliarias.service.email.EmailSenderService;
import com.manuel.zaguan_inmobiliarias.service.email.EmailVariableResolverService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

//Una inmobiliaria pide una cuenta: le llega un mail a Zaguan (app.agency-signup.notify-to) con
//los datos, y alguien la da de alta a mano. Con Reply-To de la inmobiliaria, asi se le contesta
//directo desde el mail. Cuantas solicitudes puede mandar cada IP lo limita RateLimitFilter
@Slf4j
@Service
public class AgencySignupRequestService {

    private static final String STATUS_SENT = "SENT";

    private final JpaEmailTemplateRepository jpaEmailTemplateRepository;
    private final EmailSenderService emailSenderService;
    private final EmailVariableResolverService emailVariableResolverService;
    private final String notifyTo;

    public AgencySignupRequestService(JpaEmailTemplateRepository jpaEmailTemplateRepository,
                                      EmailSenderService emailSenderService,
                                      EmailVariableResolverService emailVariableResolverService,
                                      @Value("${app.agency-signup.notify-to}") String notifyTo) {
        this.jpaEmailTemplateRepository = jpaEmailTemplateRepository;
        this.emailSenderService = emailSenderService;
        this.emailVariableResolverService = emailVariableResolverService;
        this.notifyTo = notifyTo;
    }

    public void send(AgencySignupRequest request) {
        EmailTemplate template = jpaEmailTemplateRepository.findByKey(EmailTemplateKeysEnum.AGENCY_SIGNUP_REQUEST)
                .orElseThrow(() -> {
                    log.warn("No existe la plantilla {}", EmailTemplateKeysEnum.AGENCY_SIGNUP_REQUEST);
                    return new AgencySignupNotSentException("The request could not be sent, try again later");
                });

        String email = request.email().trim().toLowerCase(Locale.ROOT);

        //HashMap y no Map.of: los opcionales pueden venir null
        Map<String, String> variables = new HashMap<>();
        variables.put("contactName", oneLine(request.contactName()));
        variables.put("companyName", oneLine(request.companyName()));
        variables.put("publicName", oneLine(request.publicName()));
        variables.put("cuit", oneLine(request.cuit()));
        variables.put("email", email);
        variables.put("phoneNumber", oneLine(request.phoneNumber()));
        variables.put("address", oneLine(request.address()));
        variables.put("webURL", orDash(oneLine(request.webURL())));
        variables.put("message", orDash(request.message() == null ? null : request.message().trim()));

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
        log.info("Solicitud de cuenta enviada para la inmobiliaria {}", variables.get("companyName"));
    }

    private static String oneLine(String value) {
        return value == null ? null : value.replaceAll("[\\r\\n\\t]+", " ").trim();
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}

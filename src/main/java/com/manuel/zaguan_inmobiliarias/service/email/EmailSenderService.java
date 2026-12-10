package com.manuel.zaguan_inmobiliarias.service.email;

import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.email.EmailResponse;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

//Manda los mails por SMTP o, si hay app.mail.brevo-api-key, por la API HTTP de Brevo.
//La API existe porque hay hostings gratuitos (Render) que bloquean los puertos de SMTP
//(25, 465 y 587): ahi el mail sale por https, que no esta bloqueado
@Slf4j
@Service
public class EmailSenderService {

    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final String brevoApiKey;
    private final RestClient restClient;

    public EmailSenderService(ObjectProvider<JavaMailSender> mailSender,
                              @Value("${app.mail.from}") String from,
                              @Value("${app.mail.brevo-api-key:}") String brevoApiKey,
                              @Value("${spring.mail.host:}") String smtpHost) {
        this.mailSender = mailSender;
        this.from = from;
        this.brevoApiKey = brevoApiKey == null ? "" : brevoApiKey.trim();
        //Sin ninguno de los dos no sale ningun mail: mejor que no arranque a que falle callado
        if (this.brevoApiKey.isEmpty() && (smtpHost == null || smtpHost.isBlank())) {
            throw new IllegalStateException("Mail is not configured: set MAIL_HOST (SMTP) or BREVO_API_KEY");
        }
        //Con timeouts, por lo mismo que el SMTP: una API colgada no traba al job de recordatorios
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    public EmailResponse sendEmail(EmailRequest request) {
        return brevoApiKey.isEmpty() ? sendWithSmtp(request) : sendWithBrevo(request);
    }

    private EmailResponse sendWithSmtp(EmailRequest request) {
        String logId = UUID.randomUUID().toString();

        try {
            JavaMailSender smtp = mailSender.getObject();
            MimeMessage message = smtp.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(from);
            helper.setTo(request.to());
            helper.setSubject(request.subject());
            helper.setText(request.body(), request.isHtml());

            if (request.cc() != null && !request.cc().isEmpty()) {
                helper.setCc(request.cc().toArray(new String[0]));
            }

            if (request.replyTo() != null && !request.replyTo().isBlank()) {
                helper.setReplyTo(request.replyTo());
            }

            smtp.send(message);

            return EmailResponse.success(logId, request);

        } catch (MessagingException | MailException | BeansException e) {
            log.error("No se pudo enviar el email {}", logId, e);
            return EmailResponse.failure(logId, request, e.getMessage());
        }
    }

    //Mismos datos que por SMTP, en el JSON de POST /v3/smtp/email. El remitente (app.mail.from)
    //tiene que estar verificado en Brevo, si no la API responde 400
    private EmailResponse sendWithBrevo(EmailRequest request) {
        String logId = UUID.randomUUID().toString();

        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("sender", address(from));
            body.put("to", List.of(Map.of("email", request.to())));
            body.put("subject", request.subject());
            body.put(request.isHtml() ? "htmlContent" : "textContent", request.body());

            if (request.cc() != null && !request.cc().isEmpty()) {
                body.put("cc", request.cc().stream().map(cc -> Map.of("email", cc)).toList());
            }

            if (request.replyTo() != null && !request.replyTo().isBlank()) {
                body.put("replyTo", Map.of("email", request.replyTo()));
            }

            restClient.post()
                    .uri(BREVO_URL)
                    .header("api-key", brevoApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            return EmailResponse.success(logId, request);

        } catch (RestClientException | AddressException e) {
            log.error("No se pudo enviar el email {} por Brevo", logId, e);
            return EmailResponse.failure(logId, request, e.getMessage());
        }
    }

    //app.mail.from puede venir como "a@b.com" o como "Zaguan <a@b.com>": Brevo los quiere separados
    private static Map<String, String> address(String value) throws AddressException {
        InternetAddress parsed = new InternetAddress(value, true);
        Map<String, String> address = new LinkedHashMap<>();
        address.put("email", parsed.getAddress());
        if (parsed.getPersonal() != null && !parsed.getPersonal().isBlank()) {
            address.put("name", parsed.getPersonal());
        }
        return address;
    }
}

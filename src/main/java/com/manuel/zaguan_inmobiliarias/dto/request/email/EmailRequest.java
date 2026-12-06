package com.manuel.zaguan_inmobiliarias.dto.request.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

//replyTo: a quien le llega la respuesta si el destinatario contesta el mail. Opcional: sin el,
//la respuesta va al remitente (app.mail.from)
public record EmailRequest(
        @NotBlank @Email String to,
        List<String> cc,
        @NotBlank String subject,
        @NotBlank String body,
        boolean isHtml,
        @Email String replyTo
) {
    public EmailRequest(String to, List<String> cc, String subject, String body, boolean isHtml) {
        this(to, cc, subject, body, isHtml, null);
    }
}

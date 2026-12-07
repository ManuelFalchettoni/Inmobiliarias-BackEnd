package com.manuel.zaguan_inmobiliarias.service.auth.password;

import com.manuel.zaguan_inmobiliarias.dto.response.email.EmailResponse;
import com.manuel.zaguan_inmobiliarias.repository.auth.JpaPasswordResetTokenRepository;
import com.manuel.zaguan_inmobiliarias.service.email.EmailSenderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

//Manda el mail de recuperacion en otro hilo, despues del commit del token.
//Asi "olvide mi contraseña" tarda lo mismo exista o no el email: si se mandara dentro del request,
//la demora del SMTP delataria que el email esta registrado
@Slf4j
@Component
public class PasswordResetMailSender {

    private static final String STATUS_SENT = "SENT";

    private final EmailSenderService emailSenderService;
    private final JpaPasswordResetTokenRepository jpaPasswordResetTokenRepository;

    public PasswordResetMailSender(EmailSenderService emailSenderService,
                                   JpaPasswordResetTokenRepository jpaPasswordResetTokenRepository) {
        this.emailSenderService = emailSenderService;
        this.jpaPasswordResetTokenRepository = jpaPasswordResetTokenRepository;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onResetRequested(PasswordResetMailRequestedEvent event) {
        EmailResponse response = emailSenderService.sendEmail(event.email());

        //Si el mail no salio, el link no le llega a nadie: se borra para que pueda pedir otro ya
        if (!STATUS_SENT.equals(response.status())) {
            log.warn("No salio el mail de recuperacion, se borra el token {}", event.resetTokenId());
            jpaPasswordResetTokenRepository.deleteById(event.resetTokenId());
        }
    }
}

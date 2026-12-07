package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.service.email.EmailSenderService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

//Le avisa a la inmobiliaria que la aprobaron o rechazaron, despues del commit: si la transaccion
//falla no le llega un aviso de algo que no paso. Si el mail no sale, EmailSenderService lo loguea
@Component
@RequiredArgsConstructor
public class AgencySignupMailSender {

    private final EmailSenderService emailSenderService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDecision(AgencySignupMailEvent event) {
        emailSenderService.sendEmail(event.email());
    }
}

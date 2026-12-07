package com.manuel.zaguan_inmobiliarias.service.auth.password;

import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;

//Se publica cuando se genero un link de recuperacion y hay que mandarlo por mail
public record PasswordResetMailRequestedEvent(Long resetTokenId, EmailRequest email) {
}

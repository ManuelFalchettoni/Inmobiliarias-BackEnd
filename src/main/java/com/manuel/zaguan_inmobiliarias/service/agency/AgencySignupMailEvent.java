package com.manuel.zaguan_inmobiliarias.service.agency;

import com.manuel.zaguan_inmobiliarias.dto.request.email.EmailRequest;

//Se publica cuando Zaguan aprobo o rechazo un alta y hay que avisarle a la inmobiliaria
public record AgencySignupMailEvent(EmailRequest email) {
}

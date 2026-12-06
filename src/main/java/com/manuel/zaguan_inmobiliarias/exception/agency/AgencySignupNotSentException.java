package com.manuel.zaguan_inmobiliarias.exception.agency;

//El mail con la solicitud no salio (SMTP caido o sin plantilla). Sale como 503: la solicitud no
//se guarda en ningun lado, asi que el front tiene que avisar que la vuelvan a mandar mas tarde
public class AgencySignupNotSentException extends RuntimeException {
    public AgencySignupNotSentException(String message) {
        super(message);
    }
}

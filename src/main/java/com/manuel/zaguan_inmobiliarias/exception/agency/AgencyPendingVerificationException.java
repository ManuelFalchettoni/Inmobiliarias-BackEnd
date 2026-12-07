package com.manuel.zaguan_inmobiliarias.exception.agency;

//Login de un usuario cuya inmobiliaria se dio de alta desde la web y Zaguan todavia no aprobo.
//Sale como 403: la contraseña estaba bien, pero todavia no puede entrar
public class AgencyPendingVerificationException extends RuntimeException {
    public AgencyPendingVerificationException(String message) {
        super(message);
    }
}

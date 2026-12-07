package com.manuel.zaguan_inmobiliarias.enums.user;

//No hay rol sin inmobiliaria: todos menos ADMIN tienen agencyId (lo controla la base, ver V3__)
public enum UserRol {
    AGENT, AGENCY, ADMIN
}

package com.manuel.zaguan_inmobiliarias.service.agency;

import java.security.SecureRandom;
import java.util.Locale;

//El codigo con el que un agente crea su cuenta en POST /api/auth/register: lo tiene solo la
//gente de la inmobiliaria y la cuenta nueva queda en ella. Sin letras que se confunden
//(0/O, 1/I/L) porque se dicta o se copia a mano
public final class AgencyRegistrationCodes {
    public static final int LENGTH = 8;
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private AgencyRegistrationCodes() {
    }

    public static String generate() {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    //Como lo escribe la persona: sin espacios y en mayusculas
    public static String normalize(String code) {
        return code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }
}

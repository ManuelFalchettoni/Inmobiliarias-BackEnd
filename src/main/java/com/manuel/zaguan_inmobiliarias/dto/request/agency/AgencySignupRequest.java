package com.manuel.zaguan_inmobiliarias.dto.request.agency;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

//Lo que manda una inmobiliaria que quiere una cuenta. Crea la inmobiliaria (PENDING) y su usuario
//AGENCY (contactName, email, phoneNumber y password), que puede entrar recien cuando Zaguan la
//aprueba desde el link del mail. Los largos son los mismos que AgencyRequest y AuthUserRequest
public record AgencySignupRequest(
        @NotBlank
        @Size(min = 3, max = 60, message = "Contact name must be between 3 and 60 characters.")
        String contactName,

        @NotBlank
        @Size(min = 3, max = 30, message = "Company name must be between 3 and 30 characters.")
        String companyName,

        @NotBlank
        @Size(min = 3, max = 30, message = "Public name must be between 3 and 30 characters.")
        String publicName,

        @NotBlank
        @Size(min = 11, max = 13, message = "Cuit must be between 11 and 13 characters.")
        String cuit,

        @NotBlank
        @Email
        @Size(min = 3, max = 100, message = "Email must be between 3 and 100 characters.")
        String email,

        //Del usuario AGENCY, que entra con email y esta contraseña
        @NotBlank
        @Size(min = 8, max = 20, message = "Password must be between 8 and 20 characters.")
        String password,

        @NotBlank
        @Size(min = 8, max = 15, message = "Phone number must be between 8 and 15 characters.")
        String phoneNumber,

        @NotBlank
        @Size(min = 6, max = 40, message = "Address must be between 6 and 40 characters.")
        String address,

        //Opcionales
        @Size(max = 255, message = "Web URL must be at most 255 characters.")
        String webURL,

        @Size(max = 1000, message = "Message must be at most 1000 characters.")
        String message
) {}

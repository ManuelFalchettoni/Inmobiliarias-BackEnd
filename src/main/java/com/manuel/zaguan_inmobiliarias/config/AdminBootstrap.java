package com.manuel.zaguan_inmobiliarias.config;

import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.user.UserRol;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

//Crea la cuenta ADMIN de Zaguan al arrancar, con ADMIN_EMAIL y ADMIN_PASSWORD. Hace falta en
//produccion: ahi no corre el seed, el registro publico pide el codigo de una inmobiliaria, y sin un ADMIN nadie puede dar
//de alta inmobiliarias.
//Solo si ese email no existe todavia: despues no toca nada, asi la contraseña que se cambie desde
//la app no vuelve a la de la variable en cada reinicio. Sin las dos variables no hace nada.
//La contraseña va por variable y nunca en un archivo del repo
@Slf4j
@Component
//Despues de DataSeeder: el seed solo carga con la base vacia, y si este creara al admin antes,
//en una base nueva de desarrollo el seed ya no cargaria
@Order(Ordered.LOWEST_PRECEDENCE)
public class AdminBootstrap implements CommandLineRunner {

    private final JpaUserRepository jpaUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String name;
    private final String phoneNumber;

    public AdminBootstrap(JpaUserRepository jpaUserRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap-admin.email}") String email,
                          @Value("${app.bootstrap-admin.password}") String password,
                          @Value("${app.bootstrap-admin.name}") String name,
                          @Value("${app.bootstrap-admin.phone-number}") String phoneNumber) {
        this.jpaUserRepository = jpaUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
        this.name = name.trim();
        this.phoneNumber = phoneNumber.trim();
    }

    @Override
    public void run(String... args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        if (jpaUserRepository.existsByEmail(email)) {
            log.debug("El admin {} ya existe, no se toca", email);
            return;
        }
        //Las mismas reglas que una contraseña elegida desde la app
        if (password.length() < 8 || password.length() > 20) {
            throw new IllegalStateException("ADMIN_PASSWORD must be between 8 and 20 characters");
        }
        if (jpaUserRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalStateException("ADMIN_PHONE " + phoneNumber + " already belongs to another user");
        }

        User admin = new User();
        admin.setName(name);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setPhoneNumber(phoneNumber);
        admin.setRol(UserRol.ADMIN);
        admin.setActive(true);
        jpaUserRepository.save(admin);
        log.info("Cuenta ADMIN creada: {}", email);
    }
}

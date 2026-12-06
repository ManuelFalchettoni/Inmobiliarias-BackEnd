package com.manuel.zaguan_inmobiliarias.service.user;

import com.manuel.zaguan_inmobiliarias.dto.request.user.UserPasswordRequest;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.exception.InvalidCurrentPasswordException;
import com.manuel.zaguan_inmobiliarias.exception.user.UserNotFoundException;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.auth.AgencyScopeService;
import lombok.AllArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

//Cambiar la contraseña es lo unico que hace: el PUT de datos ya no la toca
@Service
@AllArgsConstructor
public class UserPasswordUpdaterService {
    private final JpaUserRepository jpaUserRepository;
    private final AgencyScopeService agencyScopeService;
    private final PasswordEncoder passwordEncoder;

    @Transactional //Necesario porque no hay un metodo save para guardar el cambio
    public void updatePassword(Long id, UserPasswordRequest userPasswordRequest){
        User user = jpaUserRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        //Uno de otra inmobiliaria responde 404, igual que uno que no existe
        if (!agencyScopeService.canAccess(user.getAgencyId())) {
            throw new UserNotFoundException(id);
        }

        changePassword(user, userPasswordRequest);
    }

    //Sin control de inmobiliaria: es el propio usuario, y un USER todavia no tiene.
    //Devuelve el usuario: el cambio corta tambien la sesion actual, y el controller le arma un
    //token nuevo para que no tenga que volver a loguearse
    @Transactional
    public User updateMyPassword(UserPasswordRequest userPasswordRequest){
        Long id = agencyScopeService.currentUserId();
        User user = jpaUserRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        changePassword(user, userPasswordRequest);
        return user;
    }

    private void changePassword(User user, UserPasswordRequest userPasswordRequest){
        //Se compara contra el hash guardado: la actual tiene que coincidir para poder cambiarla
        if (!passwordEncoder.matches(userPasswordRequest.getCurrentPassword(), user.getPassword())) {
            throw new InvalidCurrentPasswordException();
        }

        //La contraseña nunca se guarda como llega: se guarda el hash de BCrypt
        user.setPassword(passwordEncoder.encode(userPasswordRequest.getPassword()));
        //Corta las sesiones abiertas con la contraseña vieja (JwtFilter compara la version)
        user.revokeTokens();
    }
}

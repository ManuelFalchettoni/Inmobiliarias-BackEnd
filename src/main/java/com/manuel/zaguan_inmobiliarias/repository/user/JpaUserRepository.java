package com.manuel.zaguan_inmobiliarias.repository.user;

import com.manuel.zaguan_inmobiliarias.entity.user.User;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JpaUserRepository extends JpaRepository<User, Long> {

    //Los vigentes. Uno dado de baja se busca con findById pelado, para poder restaurarlo
    Optional<User> findByIdAndActiveTrue(@NonNull Long id);

    //Con true salen los vigentes, con false los dados de baja
    Page<User> findAllByActive(Boolean active, Pageable pageable);

    Page<User> findAllByAgencyIdAndActive(Long agencyId, Boolean active, Pageable pageable);

    List<User> findAllByAgencyId(@NonNull Long agencyId);

    boolean existsByIdAndActiveTrue(@NonNull Long id);

    boolean existsByEmail(@NonNull String email);

    boolean existsByPhoneNumber(@NonNull String phoneNumber);

    //Para editar: busca el valor en otros usuarios, sin contar al que se esta editando
    boolean existsByEmailAndIdNot(@NonNull String email, @NonNull Long id);

    boolean existsByPhoneNumberAndIdNot(@NonNull String phoneNumber, @NonNull Long id);

    //Para el login: un usuario dado de baja no puede entrar
    Optional<User> findByEmailAndActiveTrue(@NonNull String email);
}

package com.manuel.zaguan_inmobiliarias.controller.user;

import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
import com.manuel.zaguan_inmobiliarias.service.user.UsersSearcherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuarios", description = "Usuarios de cada inmobiliaria y la cuenta propia")
@RestController
@RequestMapping("/api/users")
@AllArgsConstructor
public class UsersGetController {

    private final UsersSearcherService usersSearcherService;

    //Pageable en vez de armar el PageRequest a mano: asi respeta el tope de
    //spring.data.web.pageable.max-page-size y un size invalido no rompe.
    //active por defecto en true: el que no lo manda ve solo los vigentes
    @Operation(summary = "Listar usuarios")
    @GetMapping
    public ResponseEntity<Page<UserResponse>> getUsers(
            @RequestParam(required = false) Long agencyId,
            @RequestParam(defaultValue = "true") Boolean active,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable){

        //agencyId lo respeta solo el admin: una inmobiliaria ve siempre su equipo
        Page<UserResponse> usersResponse = usersSearcherService.findAll(agencyId, active, pageable);
        return ResponseEntity.ok(usersResponse);
    }
}

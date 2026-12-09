package com.manuel.zaguan_inmobiliarias.controller.user;

import com.manuel.zaguan_inmobiliarias.dto.request.user.UserUpdateRequest;
import com.manuel.zaguan_inmobiliarias.dto.response.user.UserResponse;
import com.manuel.zaguan_inmobiliarias.service.user.UserUpdaterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Usuarios", description = "Usuarios de cada inmobiliaria y la cuenta propia")
@RestController
@RequestMapping("/api/users")
@AllArgsConstructor
public class UserUpdaterController {
    private final UserUpdaterService userUpdaterService;

    @Operation(summary = "Actualizar usuario")
    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> put (@PathVariable Long id,
                                             @Valid @RequestBody UserUpdateRequest userUpdateRequest){
        UserResponse userResponse = userUpdaterService.update(id, userUpdateRequest);
        return ResponseEntity.ok(userResponse);
    }

}

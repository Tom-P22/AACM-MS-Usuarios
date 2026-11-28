package cl.municipalidad.usuarios.controller;

import cl.municipalidad.usuarios.model.PerfilUsuario;
import cl.municipalidad.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/usuarios/perfil")
@RequiredArgsConstructor
public class PerfilController {
    private final UsuarioService usuarios;

    @GetMapping
    public UsuarioService.PerfilCuenta consultar(Authentication autenticacion) {
        return usuarios.consultarPerfil(id(autenticacion));
    }

    @PutMapping
    public UsuarioService.PerfilCuenta actualizar(Authentication autenticacion, @Valid @RequestBody Cambio cambio) {
        if (cambio.perfil().nombre() == null || cambio.perfil().nombre().isBlank()
                || cambio.perfil().apellidos() == null || cambio.perfil().apellidos().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Completa el nombre y los apellidos.");
        }
        return usuarios.guardarPerfil(id(autenticacion), cambio.correo(), cambio.perfil());
    }

    private Long id(Authentication autenticacion) {
        if (autenticacion != null && autenticacion.getDetails() instanceof Long id) return id;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vuelve a iniciar sesión.");
    }

    public record Cambio(@NotBlank @Email @Size(max = 254) String correo,
                         @Valid @NotNull PerfilUsuario perfil) {}
}

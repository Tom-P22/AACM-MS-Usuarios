package cl.municipalidad.usuarios.model;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Embeddable
public record PerfilUsuario(
        @Column(name = "perfil_nombre") @Size(max = 100) String nombre,
        @Size(max = 100) String apellidos,
        @Past LocalDate fechaNac,
        @Size(max = 100) String region,
        @Size(max = 100) String comuna,
        @Size(max = 255) String direccion,
        @Size(max = 30) String telefono,
        @Size(max = 100) String deporteFavorito,
        @Column(columnDefinition = "MEDIUMTEXT") @Size(max = 409700)
        @Pattern(regexp = "(?:|/img/[^<>]*|data:image/(?:png|jpeg|webp);base64,[A-Za-z0-9+/=]+)") String avatar) {}

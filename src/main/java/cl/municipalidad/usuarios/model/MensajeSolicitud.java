package cl.municipalidad.usuarios.model;

import java.time.Instant;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Column;
import jakarta.persistence.Lob;

@Embeddable
public record MensajeSolicitud(boolean administrador, Instant enviada,
                               @Column(length = 2000) String texto,
                               @Lob @Column(columnDefinition = "MEDIUMTEXT") String adjunto) {}

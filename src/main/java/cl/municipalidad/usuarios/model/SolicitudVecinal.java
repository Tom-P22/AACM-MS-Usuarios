package cl.municipalidad.usuarios.model;

import java.time.Instant;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "solicitudes_vecinales")
@Getter
@Setter
public class SolicitudVecinal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long usuarioId;
    private String tipo;
    private String estado;
    private String nombre;
    private String correo;
    private Instant creada;
    @Column(length = 2000)
    private String mensaje;
    @Lob @Column(columnDefinition = "MEDIUMTEXT")
    private String adjunto;
    @Column(length = 2000)
    private String respuesta;
    @Lob @Column(columnDefinition = "MEDIUMTEXT")
    private String fotoRespuesta;
    private Integer descuento;
    private Instant cerrada;
    @ElementCollection
    @CollectionTable(name = "mensajes_solicitud_vecinal", joinColumns = @JoinColumn(name = "solicitud_id"))
    @OrderColumn(name = "posicion")
    private java.util.List<MensajeSolicitud> mensajes = new java.util.ArrayList<>();
}

package cl.municipalidad.usuarios.model;

import java.time.LocalDate;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "noticias_municipales")
@Getter
@Setter
public class NoticiaMunicipal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 150)
    private String titulo;
    @Column(nullable = false, length = 30)
    private String categoria;
    @Column(nullable = false, length = 3000)
    private String texto;
    @Lob @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String imagen;
    @Column(nullable = false)
    private LocalDate fecha;
    @Column(nullable = false)
    private boolean active = true;
}

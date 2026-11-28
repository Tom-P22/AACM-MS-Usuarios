package cl.municipalidad.usuarios.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import cl.municipalidad.usuarios.model.NoticiaMunicipal;
import cl.municipalidad.usuarios.repository.NoticiaMunicipalRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/usuarios/noticias")
@RequiredArgsConstructor
public class NoticiasController {
    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    private static final Set<String> CATEGORIAS = Set.of("Comunidad", "Infraestructura", "Talleres", "Deportes");
    private static final Set<String> MIME = Set.of("data:image/png;base64", "data:image/jpeg;base64", "data:image/webp;base64");

    private final NoticiaMunicipalRepository noticias;

    public record Edicion(@NotBlank @Size(min = 5, max = 150) String titulo, @NotBlank String categoria,
                          @NotBlank @Size(min = 10, max = 3000) String texto,
                          @NotBlank @Size(max = 2_800_000) String imagen) {}
    public record Estado(@jakarta.validation.constraints.NotNull Boolean active) {}

    @GetMapping
    public List<NoticiaMunicipal> publicadas() {
        return noticias.findByActiveTrueAndFechaLessThanEqualOrderByFechaDescIdDesc(LocalDate.now(CHILE));
    }

    @GetMapping("/administracion")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<NoticiaMunicipal> administracion() {
        return noticias.findAllByOrderByFechaDescIdDesc();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public NoticiaMunicipal publicar(@Valid @RequestBody Edicion edicion) {
        var noticia = new NoticiaMunicipal();
        noticia.setFecha(LocalDate.now(CHILE));
        return noticias.save(aplicar(noticia, edicion));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public NoticiaMunicipal editar(@PathVariable Long id, @Valid @RequestBody Edicion edicion) {
        return aplicar(buscar(id), edicion);
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public NoticiaMunicipal cambiarEstado(@PathVariable Long id, @Valid @RequestBody Estado estado) {
        var noticia = buscar(id);
        noticia.setActive(estado.active());
        return noticia;
    }

    private NoticiaMunicipal buscar(Long id) {
        return noticias.editarPorId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private NoticiaMunicipal aplicar(NoticiaMunicipal noticia, Edicion edicion) {
        if (!CATEGORIAS.contains(edicion.categoria()) || edicion.titulo().trim().length() < 5
                || edicion.texto().trim().length() < 10 || !imagenValida(edicion.imagen())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revisa el título, la categoría, el texto y la imagen.");
        }
        noticia.setTitulo(edicion.titulo().trim());
        noticia.setCategoria(edicion.categoria());
        noticia.setTexto(edicion.texto().trim());
        noticia.setImagen(edicion.imagen());
        return noticia;
    }

    private boolean imagenValida(String imagen) {
        if (imagen.matches("/img/[A-Za-z0-9_-]+[.](jpg|jpeg|png|webp)")) return true;
        int separador = imagen.indexOf(',');
        if (separador < 0 || !MIME.contains(imagen.substring(0, separador))) return false;
        try {
            byte[] bytes = Base64.getDecoder().decode(imagen.substring(separador + 1));
            if (bytes.length < 12 || bytes.length > 2 * 1024 * 1024) return false;
            return switch (imagen.substring(0, separador)) {
                case "data:image/png;base64" -> bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
                case "data:image/jpeg;base64" -> bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff;
                default -> bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                        && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            };
        } catch (IllegalArgumentException invalida) {
            return false;
        }
    }
}

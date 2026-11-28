package cl.municipalidad.usuarios.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;

import cl.municipalidad.usuarios.model.SolicitudVecinal;
import cl.municipalidad.usuarios.repository.SolicitudVecinalRepository;
import cl.municipalidad.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/usuarios/solicitudes")
@RequiredArgsConstructor
public class SolicitudesController {
    private final SolicitudVecinalRepository solicitudes;
    private final UsuarioService usuarios;
    private static final ZoneId CHILE = ZoneId.of("America/Santiago");

    public enum Tipo { CONTACTO, COLEGIO, EMPRESA_PRIVADA, FUNDACION_BENEFICA, TERCERA_EDAD }
    public enum Estado { PENDIENTE, EN_REVISION, RESPONDIDA, APROBADA, RECHAZADA }

    @GetMapping
    public List<Resumen> propias(Authentication auth) {
        return solicitudes.findByUsuarioIdOrderByCreadaDesc(id(auth)).stream().map(Resumen::of).toList();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<Resumen> todas() {
        return solicitudes.findAllByOrderByCreadaDesc().stream().map(Resumen::of).toList();
    }

    @GetMapping("/{solicitud}")
    public SolicitudVecinal detalle(@PathVariable Long solicitud, Authentication auth) {
        Long usuario = id(auth);
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ADMIN"));
        return (admin ? solicitudes.findById(solicitud) : solicitudes.findByIdAndUsuarioId(solicitud, usuario))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Resumen crear(Authentication auth, @Valid @RequestBody Nueva nueva) {
        Long usuario = id(auth);
        var perfil = usuarios.consultarPerfil(usuario);
        if (nueva.tipo() == Tipo.TERCERA_EDAD && (perfil.perfil() == null || perfil.perfil().fechaNac() == null
                || perfil.perfil().fechaNac().plusYears(60).isAfter(LocalDate.now(CHILE)))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debes tener al menos 60 años según tu perfil.");
        }
        var adjunto = validarAdjunto(nueva.adjunto(), nueva.tipo() != Tipo.CONTACTO);
        if (nueva.tipo() != Tipo.CONTACTO && adjunto == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adjunta un documento que acredite el beneficio.");
        }
        var registro = new SolicitudVecinal();
        registro.setUsuarioId(usuario);
        registro.setTipo(nueva.tipo().name());
        registro.setEstado(Estado.PENDIENTE.name());
        registro.setNombre(perfil.cuenta().getNombre());
        registro.setCorreo(perfil.cuenta().getEmail());
        registro.setCreada(Instant.now());
        registro.setMensaje(nueva.mensaje().trim());
        registro.setAdjunto(adjunto);
        return Resumen.of(solicitudes.save(registro));
    }

    @PutMapping("/admin/{solicitud}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public Resumen responder(@PathVariable Long solicitud, @Valid @RequestBody Revision revision) {
        var registro = solicitudes.findById(solicitud)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean beneficio = !Tipo.CONTACTO.name().equals(registro.getTipo());
        boolean aprobada = revision.estado() == Estado.APROBADA;
        if ((beneficio && revision.estado() == Estado.RESPONDIDA) ||
                (!beneficio && (aprobada || revision.estado() == Estado.RECHAZADA))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado no corresponde al tipo de solicitud.");
        }

        Integer descuento = null;
        if (aprobada) {
            var titular = usuarios.consultarPerfil(registro.getUsuarioId());
            if (Tipo.TERCERA_EDAD.name().equals(registro.getTipo())) {
                if (titular.perfil() == null || titular.perfil().fechaNac() == null ||
                        titular.perfil().fechaNac().plusYears(60).isAfter(LocalDate.now(CHILE))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "La fecha del perfil ya no cumple el requisito.");
                }
                descuento = 20;
            } else {
                descuento = revision.descuento();
                if (descuento == null || descuento < 1 || descuento > 40) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un descuento entre 1% y 40%.");
                }
            }
        }
        registro.setEstado(revision.estado().name());
        registro.setRespuesta(revision.mensaje().trim());
        registro.setFotoRespuesta(validarAdjunto(revision.foto(), false));
        registro.setDescuento(descuento);
        return Resumen.of(solicitudes.save(registro));
    }

    @GetMapping("/descuento")
    public Descuento descuento(Authentication auth) {
        return new Descuento(solicitudes.findByUsuarioIdAndEstado(id(auth), Estado.APROBADA.name()).stream()
                .map(SolicitudVecinal::getDescuento).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0));
    }

    private Long id(Authentication auth) {
        if (auth != null && auth.getDetails() instanceof Long id) return id;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    private String validarAdjunto(String adjunto, boolean permitePdf) {
        if (adjunto == null || adjunto.isBlank()) return null;
        var separador = adjunto.indexOf(',');
        if (separador < 0 || adjunto.length() > 2_800_000) throw archivoInvalido();
        var mime = adjunto.substring(0, separador);
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(adjunto.substring(separador + 1)); }
        catch (IllegalArgumentException error) { throw archivoInvalido(); }
        if (bytes.length > 2 * 1024 * 1024 || bytes.length < 12) throw archivoInvalido();
        boolean valido = switch (mime) {
            case "data:image/png;base64" -> bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
            case "data:image/jpeg;base64" -> bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff;
            case "data:image/webp;base64" -> new String(bytes, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF")
                    && new String(bytes, 8, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
            case "data:application/pdf;base64" -> permitePdf && new String(bytes, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-");
            default -> false;
        };
        if (!valido) throw archivoInvalido();
        return adjunto;
    }

    private ResponseStatusException archivoInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de archivo inválido o superior a 2 MB.");
    }

    public record Nueva(@NotNull Tipo tipo, @NotBlank @Size(max = 2000) String mensaje, String adjunto) {}
    public record Revision(@NotNull Estado estado, @NotBlank @Size(max = 2000) String mensaje, String foto, Integer descuento) {}
    public record Descuento(int porcentaje) {}
    public record Resumen(Long id, String tipo, String estado, String nombre, Instant creada, Integer descuento) {
        static Resumen of(SolicitudVecinal item) {
            return new Resumen(item.getId(), item.getTipo(), item.getEstado(), item.getNombre(), item.getCreada(), item.getDescuento());
        }
    }
}

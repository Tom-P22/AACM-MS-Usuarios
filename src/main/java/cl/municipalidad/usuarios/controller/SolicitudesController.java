package cl.municipalidad.usuarios.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;

import cl.municipalidad.usuarios.model.SolicitudVecinal;
import cl.municipalidad.usuarios.model.MensajeSolicitud;
import org.springframework.transaction.annotation.Transactional;
import cl.municipalidad.usuarios.repository.SolicitudVecinalRepository;
import cl.municipalidad.usuarios.repository.UsuarioRepository;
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
    private final UsuarioRepository cuentas;
    private static final ZoneId CHILE = ZoneId.of("America/Santiago");

    public enum Tipo {
        CONTACTO, CAMBIO_DATOS, PERSONALIZADA, COLEGIO, EMPRESA_PRIVADA, FUNDACION_BENEFICA, TERCERA_EDAD;

        boolean beneficio() {
            return this == COLEGIO || this == EMPRESA_PRIVADA || this == FUNDACION_BENEFICA || this == TERCERA_EDAD;
        }
    }
    public enum Estado { PENDIENTE, EN_REVISION, RESPONDIDA, APROBADA, RECHAZADA, REVOCADA }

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
    @Transactional(readOnly = true)
    public Detalle detalle(@PathVariable Long solicitud, Authentication auth) {
        Long usuario = id(auth);
        return Detalle.of(solicitudes.findByIdAndUsuarioId(solicitud, usuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    @GetMapping("/admin/{solicitud}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional(readOnly = true)
    public Detalle detalleAdministrativo(@PathVariable Long solicitud) {
        return Detalle.of(solicitudes.findById(solicitud)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    @PostMapping("/{solicitud}/mensajes")
    @Transactional
    public Detalle mensaje(@PathVariable Long solicitud, Authentication auth, @Valid @RequestBody Mensaje mensaje) {
        return enviarMensaje(paraEditar(solicitud, auth, false), false, mensaje);
    }

    @PostMapping("/admin/{solicitud}/mensajes")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public Detalle mensajeAdministrativo(@PathVariable Long solicitud, Authentication auth, @Valid @RequestBody Mensaje mensaje) {
        return enviarMensaje(paraEditar(solicitud, auth, true), true, mensaje);
    }

    private Detalle enviarMensaje(SolicitudVecinal registro, boolean administrativo, Mensaje mensaje) {
        abierta(registro);
        agregarMensaje(registro, administrativo, mensaje.texto(), validarAdjunto(mensaje.adjunto(), true));
        return Detalle.of(registro);
    }

    @PutMapping("/{solicitud}/cerrar")
    @Transactional
    public Detalle cerrar(@PathVariable Long solicitud, Authentication auth) {
        return cerrar(paraEditar(solicitud, auth, false));
    }

    @PutMapping("/admin/{solicitud}/cerrar")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public Detalle cerrarAdministrativamente(@PathVariable Long solicitud, Authentication auth) {
        return cerrar(paraEditar(solicitud, auth, true));
    }

    private Detalle cerrar(SolicitudVecinal registro) {
        if (registro.getCerrada() == null) registro.setCerrada(Instant.now());
        return Detalle.of(registro);
    }

    private SolicitudVecinal paraEditar(Long solicitud, Authentication auth, boolean administrativo) {
        Long usuario = id(auth);
        if (administrativo && !admin(auth)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return solicitudes.bloquear(solicitud).filter(registro -> administrativo || usuario.equals(registro.getUsuarioId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private boolean admin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ADMIN"));
    }

    private void abierta(SolicitudVecinal registro) {
        if (registro.getCerrada() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud está cerrada.");
        }
    }

    private void agregarMensaje(SolicitudVecinal registro, boolean admin, String mensaje, String adjunto) {
        if (registro.getMensajes().isEmpty() && registro.getRespuesta() != null) {
            registro.getMensajes().add(new MensajeSolicitud(true, null, registro.getRespuesta(), registro.getFotoRespuesta()));
        }
        registro.getMensajes().add(new MensajeSolicitud(admin, Instant.now(), mensaje.trim(), adjunto));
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
        if (nueva.tipo().beneficio() && adjunto == null) {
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
    @Transactional
    public Resumen responder(@PathVariable Long solicitud, Authentication auth, @Valid @RequestBody Revision revision) {
        var registro = paraEditar(solicitud, auth, true);
        abierta(registro);
        boolean beneficio = Tipo.valueOf(registro.getTipo()).beneficio();
        boolean aprobada = revision.estado() == Estado.APROBADA;
        if (revision.estado() == Estado.REVOCADA || (beneficio && revision.estado() == Estado.RESPONDIDA) ||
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
        var foto = validarAdjunto(revision.foto(), false);
        agregarMensaje(registro, true, revision.mensaje(), foto);
        registro.setRespuesta(revision.mensaje().trim());
        registro.setFotoRespuesta(foto);
        if (revision.cerrar()) registro.setCerrada(Instant.now());
        registro.setDescuento(descuento);
        return Resumen.of(solicitudes.save(registro));
    }

    @GetMapping("/admin/usuarios/{usuarioId}/beneficios")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional(readOnly = true)
    public List<Descuento> beneficios(@PathVariable Long usuarioId) {
        return beneficiosActivos(usuarioId).stream()
                .map(registro -> new Descuento(registro.getDescuento(), registro.getTipo()))
                .distinct().toList();
    }

    @PutMapping("/admin/usuarios/{usuarioId}/beneficios/{tipo}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public List<Descuento> asignarBeneficio(@PathVariable Long usuarioId, @PathVariable Tipo tipo,
                                           @RequestBody Asignacion asignacion) {
        if (!tipo.beneficio()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige un tipo de beneficio.");
        var cuenta = cuentas.bloquearActivo(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Integer porcentaje = asignacion.porcentaje();
        if (tipo == Tipo.TERCERA_EDAD) {
            var perfil = usuarios.consultarPerfil(usuarioId).perfil();
            if (perfil == null || perfil.fechaNac() == null || perfil.fechaNac().plusYears(60).isAfter(LocalDate.now(CHILE))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La fecha del perfil no cumple el requisito de 60 años.");
            }
            porcentaje = 20;
        } else if (porcentaje == null || porcentaje < 1 || porcentaje > 40) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un descuento entre 1% y 40%.");
        }
        var vigentes = beneficiosActivos(usuarioId).stream()
                .filter(registro -> tipo.name().equals(registro.getTipo())).toList();
        if (vigentes.isEmpty()) {
            var registro = new SolicitudVecinal();
            var ahora = Instant.now();
            registro.setUsuarioId(usuarioId);
            registro.setTipo(tipo.name());
            registro.setEstado(Estado.APROBADA.name());
            registro.setNombre(cuenta.getNombre());
            registro.setCorreo(cuenta.getEmail());
            registro.setMensaje("Beneficio asignado por administración.");
            registro.setCreada(ahora);
            registro.setCerrada(ahora);
            registro.setDescuento(porcentaje);
            solicitudes.save(registro);
        } else {
            for (var registro : vigentes) registro.setDescuento(porcentaje);
        }
        return beneficios(usuarioId);
    }

    @DeleteMapping("/admin/usuarios/{usuarioId}/beneficios/{tipo}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public List<Descuento> revocarBeneficio(@PathVariable Long usuarioId, @PathVariable Tipo tipo) {
        cuentas.bloquearActivo(usuarioId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var ahora = Instant.now();
        for (var registro : beneficiosActivos(usuarioId)) {
            if (tipo.name().equals(registro.getTipo())) {
                registro.setEstado(Estado.REVOCADA.name());
                if (registro.getCerrada() == null) registro.setCerrada(ahora);
            }
        }
        return beneficios(usuarioId);
    }

    private List<SolicitudVecinal> beneficiosActivos(Long usuarioId) {
        return solicitudes.findByUsuarioIdAndEstado(usuarioId, Estado.APROBADA.name()).stream()
                .filter(registro -> registro.getDescuento() != null).toList();
    }

    @GetMapping("/descuento")
    public Descuento descuento(Authentication auth) {
        return beneficiosActivos(id(auth)).stream()
                .max(java.util.Comparator.comparing(SolicitudVecinal::getDescuento).thenComparing(SolicitudVecinal::getId))
                .map(registro -> new Descuento(registro.getDescuento(), registro.getTipo()))
                .orElse(new Descuento(0, null));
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
    public record Mensaje(@NotBlank @Size(max = 2000) String texto, String adjunto) {}
    public record Revision(@NotNull Estado estado, @NotBlank @Size(max = 2000) String mensaje, String foto, Integer descuento, boolean cerrar) {}
    public record Descuento(int porcentaje, String tipo) {}
    public record Asignacion(Integer porcentaje) {}
    public record Detalle(Long id, String tipo, String estado, String nombre, Instant creada, Integer descuento,
                          Instant cerrada, String mensaje, String adjunto, String respuesta, String fotoRespuesta,
                          List<MensajeSolicitud> mensajes) {
        static Detalle of(SolicitudVecinal item) {
            return new Detalle(item.getId(), item.getTipo(), item.getEstado(), item.getNombre(), item.getCreada(),
                    item.getDescuento(), item.getCerrada(), item.getMensaje(), item.getAdjunto(), item.getRespuesta(),
                    item.getFotoRespuesta(), List.copyOf(item.getMensajes()));
        }
    }

    public record Resumen(Long id, String tipo, String estado, String nombre, Instant creada, Integer descuento, Instant cerrada, String correo, String mensaje) {
        static Resumen of(SolicitudVecinal item) {
            return new Resumen(item.getId(), item.getTipo(), item.getEstado(), item.getNombre(), item.getCreada(), item.getDescuento(), item.getCerrada(), item.getCorreo(), item.getMensaje());
        }
    }
}

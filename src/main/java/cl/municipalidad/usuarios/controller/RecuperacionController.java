package cl.municipalidad.usuarios.controller;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import cl.municipalidad.usuarios.repository.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/usuarios/credenciales")
public class RecuperacionController {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final String remitente;
    private final String origen;
    private final String clave;
    private final RestClient correo;
    private final SecureRandom random = new SecureRandom();

    public RecuperacionController(UsuarioRepository usuarios, PasswordEncoder passwordEncoder,
            @Value("${AACM_RESET_RESEND_KEY:}") String clave,
            @Value("${AACM_RESET_FROM:}") String remitente,
            @Value("${AACM_RESET_ORIGIN:}") String origen) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.clave = clave;
        this.remitente = remitente;
        this.origen = origen;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(4));
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.correo = RestClient.builder().baseUrl("https://api.resend.com").requestFactory(factory).build();
    }

    @PostMapping("/solicitar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public void solicitar(@Valid @RequestBody Inicio datos) {
        if (clave.isBlank() || remitente.isBlank() || origen.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El envío de correo de recuperación aún no está configurado.");
        }
        usuarios.lockPorCorreo(datos.correo().trim().toLowerCase(Locale.ROOT)).ifPresent(usuario -> {
            var ahora = Instant.now();
            if (usuario.getResetEnviado() != null && usuario.getResetEnviado().plusSeconds(120).isAfter(ahora)) return;
            var bytes = new byte[32];
            random.nextBytes(bytes);
            var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            var enlace = URI.create(origen.replaceFirst("/$", "") + "/recuperar-clave#token=" + token);
            try {
                correo.post().uri("/emails").headers(h -> h.setBearerAuth(clave))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("from", remitente, "to", List.of(usuario.getEmail()),
                                "subject", "Recupera tu contraseña de AACM",
                                "text", "Puedes cambiar tu contraseña en este enlace durante los próximos 20 minutos: " + enlace))
                        .retrieve().toBodilessEntity();
            } catch (RestClientException error) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("El proveedor no pudo enviar un correo de recuperación.");
                return;
            }
            usuario.setResetHash(hash(token));
            usuario.setResetEnviado(ahora);
        });
    }

    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void restablecer(@Valid @RequestBody Cambio datos) {
        if (datos.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña supera el largo permitido.");
        }
        var usuario = usuarios.lockPorToken(hash(datos.token())).orElseThrow(this::enlaceInvalido);
        if (usuario.getResetEnviado() == null || !usuario.getResetEnviado().plusSeconds(1200).isAfter(Instant.now())) {
            throw enlaceInvalido();
        }
        usuario.setPassword(passwordEncoder.encode(datos.password()));
        usuario.setResetHash(null);
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
    }

    private ResponseStatusException enlaceInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "El enlace no está disponible. Solicita uno nuevo.");
    }

    public record Inicio(@NotBlank @Email @Size(max = 254) String correo) {}
    public record Cambio(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String token, @NotBlank @Size(min = 8, max = 72) String password) {}
}

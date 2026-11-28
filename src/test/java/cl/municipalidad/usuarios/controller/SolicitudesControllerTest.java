package cl.municipalidad.usuarios.controller;

import java.util.List;
import java.util.Optional;
import cl.municipalidad.usuarios.model.SolicitudVecinal;
import cl.municipalidad.usuarios.repository.SolicitudVecinalRepository;
import cl.municipalidad.usuarios.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SolicitudesControllerTest {
    @Test
    void conservaLaRespuestaAnteriorYPermiteConversarHastaCerrar() {
        var repositorio = mock(SolicitudVecinalRepository.class);
        var controller = new SolicitudesController(repositorio, mock(UsuarioService.class));
        var ticket = new SolicitudVecinal();
        ticket.setId(9L);
        ticket.setUsuarioId(4L);
        ticket.setTipo("CONTACTO");
        ticket.setEstado("RESPONDIDA");
        ticket.setRespuesta("Primera respuesta");
        when(repositorio.bloquear(9L)).thenReturn(Optional.of(ticket));
        var vecino = cuenta(4L, "ADMIN");
        var admin = cuenta(1L, "ADMIN");

        var actualizada = controller.mensaje(9L, vecino, new SolicitudesController.Mensaje("Quedó una duda", null));
        assertEquals("Primera respuesta", actualizada.mensajes().getFirst().texto());
        assertFalse(actualizada.mensajes().getLast().administrador());
        var respondida = controller.mensajeAdministrativo(9L, admin, new SolicitudesController.Mensaje("Segunda respuesta", null));
        assertTrue(respondida.mensajes().getLast().administrador());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class, () ->
                controller.mensajeAdministrativo(9L, cuenta(4L, "VECINO"), new SolicitudesController.Mensaje("Otro", null))).getStatusCode());
        assertNotNull(controller.cerrar(9L, vecino).cerrada());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () ->
                controller.mensajeAdministrativo(9L, admin, new SolicitudesController.Mensaje("Otro mensaje", null))).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () ->
                controller.cerrar(9L, cuenta(7L, "VECINO"))).getStatusCode());
    }

    private UsernamePasswordAuthenticationToken cuenta(Long id, String autoridad) {
        var auth = new UsernamePasswordAuthenticationToken("demo", "", List.of(new SimpleGrantedAuthority(autoridad)));
        auth.setDetails(id);
        return auth;
    }
}

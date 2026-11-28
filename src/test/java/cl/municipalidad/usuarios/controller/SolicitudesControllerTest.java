package cl.municipalidad.usuarios.controller;

import java.util.List;
import java.util.Optional;
import cl.municipalidad.usuarios.model.SolicitudVecinal;
import cl.municipalidad.usuarios.model.Usuario;
import cl.municipalidad.usuarios.repository.UsuarioRepository;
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
        var controller = new SolicitudesController(repositorio, mock(UsuarioService.class), mock(UsuarioRepository.class));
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

    @Test
    void asignaActualizaYRevocaElDescuentoDeLaCuenta() {
        var repositorio = mock(SolicitudVecinalRepository.class);
        var usuarios = mock(UsuarioRepository.class);
        var controller = new SolicitudesController(repositorio, mock(UsuarioService.class), usuarios);
        var usuario = new Usuario();
        usuario.setNombre("Vecino de prueba");
        usuario.setEmail("vecino@example.com");
        when(usuarios.bloquearActivo(4L)).thenReturn(Optional.of(usuario));
        var registros = new java.util.ArrayList<SolicitudVecinal>();
        when(repositorio.findByUsuarioIdAndEstado(4L, "APROBADA")).thenAnswer(invocacion ->
                registros.stream().filter(registro -> "APROBADA".equals(registro.getEstado())).toList());
        when(repositorio.save(any(SolicitudVecinal.class))).thenAnswer(invocacion -> {
            SolicitudVecinal registro = invocacion.getArgument(0);
            registro.setId((long) registros.size() + 1);
            registros.add(registro);
            return registro;
        });
        var colegio = SolicitudesController.Tipo.COLEGIO;
        var fundacion = SolicitudesController.Tipo.FUNDACION_BENEFICA;
        var auth = cuenta(4L, "VECINO");

        controller.asignarBeneficio(4L, colegio, new SolicitudesController.Asignacion(15));
        controller.asignarBeneficio(4L, fundacion, new SolicitudesController.Asignacion(10));
        controller.asignarBeneficio(4L, colegio, new SolicitudesController.Asignacion(25));
        assertEquals(2, registros.size());
        assertEquals(new SolicitudesController.Descuento(25, "COLEGIO"), controller.descuento(auth));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () ->
                controller.asignarBeneficio(4L, colegio, new SolicitudesController.Asignacion(41))).getStatusCode());

        controller.revocarBeneficio(4L, colegio);
        assertEquals("REVOCADA", registros.getFirst().getEstado());
        assertEquals(new SolicitudesController.Descuento(10, "FUNDACION_BENEFICA"), controller.descuento(auth));
    }

    private UsernamePasswordAuthenticationToken cuenta(Long id, String autoridad) {
        var auth = new UsernamePasswordAuthenticationToken("demo", "", List.of(new SimpleGrantedAuthority(autoridad)));
        auth.setDetails(id);
        return auth;
    }
}

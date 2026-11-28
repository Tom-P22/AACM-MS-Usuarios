package cl.municipalidad.usuarios.repository;

import java.util.List;
import java.util.Optional;
import cl.municipalidad.usuarios.model.SolicitudVecinal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitudVecinalRepository extends JpaRepository<SolicitudVecinal, Long> {
    List<SolicitudVecinal> findByUsuarioIdOrderByCreadaDesc(Long usuarioId);
    List<SolicitudVecinal> findAllByOrderByCreadaDesc();
    Optional<SolicitudVecinal> findByIdAndUsuarioId(Long id, Long usuarioId);
    List<SolicitudVecinal> findByUsuarioIdAndEstado(Long usuarioId, String estado);
}

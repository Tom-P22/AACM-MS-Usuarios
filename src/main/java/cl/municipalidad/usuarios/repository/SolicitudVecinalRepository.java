package cl.municipalidad.usuarios.repository;

import java.util.List;
import java.util.Optional;
import cl.municipalidad.usuarios.model.SolicitudVecinal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitudVecinalRepository extends JpaRepository<SolicitudVecinal, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT s FROM SolicitudVecinal s WHERE s.id = :id")
    Optional<SolicitudVecinal> bloquear(@org.springframework.data.repository.query.Param("id") Long id);

    List<SolicitudVecinal> findByUsuarioIdOrderByCreadaDesc(Long usuarioId);
    List<SolicitudVecinal> findAllByOrderByCreadaDesc();
    Optional<SolicitudVecinal> findByIdAndUsuarioId(Long id, Long usuarioId);
    List<SolicitudVecinal> findByUsuarioIdAndEstado(Long usuarioId, String estado);
}

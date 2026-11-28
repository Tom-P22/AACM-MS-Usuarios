package cl.municipalidad.usuarios.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import cl.municipalidad.usuarios.model.NoticiaMunicipal;

public interface NoticiaMunicipalRepository extends JpaRepository<NoticiaMunicipal, Long> {
    List<NoticiaMunicipal> findByActiveTrueAndFechaLessThanEqualOrderByFechaDescIdDesc(LocalDate fecha);
    List<NoticiaMunicipal> findAllByOrderByFechaDescIdDesc();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select n from NoticiaMunicipal n where n.id = :id")
    java.util.Optional<NoticiaMunicipal> editarPorId(@org.springframework.data.repository.query.Param("id") Long id);
}

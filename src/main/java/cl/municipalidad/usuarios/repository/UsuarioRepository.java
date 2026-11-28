package cl.municipalidad.usuarios.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.municipalidad.usuarios.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    boolean existsByRut(String rut);

    boolean existsByEmail(String email);

    Optional<Usuario> findByEmailAndActivoTrue(String email);

    Optional<Usuario> findByRutAndActivoTrue(String rut);

    List<Usuario> findByActivoTrue();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.id = :id and u.activo = true")
    Optional<Usuario> bloquearActivo(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<Usuario> findByIdAndActivoTrue(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.email = :correo and u.activo = true")
    Optional<Usuario> lockPorCorreo(@org.springframework.data.repository.query.Param("correo") String correo);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.resetHash = :hash and u.activo = true")
    Optional<Usuario> lockPorToken(@org.springframework.data.repository.query.Param("hash") String hash);
}

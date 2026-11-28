package cl.municipalidad.usuarios.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import cl.municipalidad.usuarios.dto.UsuarioAuthDTO;
import cl.municipalidad.usuarios.dto.request.UsuarioRequestDTO;
import cl.municipalidad.usuarios.dto.response.UsuarioResponseDTO;
import cl.municipalidad.usuarios.exception.BadRequestException;
import cl.municipalidad.usuarios.exception.ResourceNotFoundException;
import cl.municipalidad.usuarios.model.Usuario; 
import cl.municipalidad.usuarios.model.PerfilUsuario;
import cl.municipalidad.usuarios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j

public class  UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioResponseDTO crearUsuario(UsuarioRequestDTO request) {

        if(usuarioRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("El email ya está registrado");
        }

        if(usuarioRepository.existsByRut(request.getRut())) {
            throw new RuntimeException("El RUT ya está registrado");
        }

        Usuario nuevoUsuario = Usuario.builder()
                .rut(request.getRut())
                .nombre(request.getNombre())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .rolUsuario(request.getRolUsuario())
                .tipoUsuario(request.getTipoUsuario())
                .perfil(request.getPerfil())
                .activo(true)
                .build();

        return mapToDTO(usuarioRepository.save(nuevoUsuario));
    }

    public List<UsuarioResponseDTO> obtenerTodosLosUsuarios() {
        return usuarioRepository.findByActivoTrue().stream()
                .map(usuario -> {
                    var cuenta = mapToDTO(usuario);
                    if (usuario.getPerfil() != null) cuenta.setComuna(usuario.getPerfil().comuna());
                    return cuenta;
                })
                .toList();
    }

    public UsuarioResponseDTO obtenerUsuarioPorId(Long id) {
        Usuario usuario = usuarioRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con ID: " + id));
        return mapToDTO(usuario);
    }

    public PerfilCuenta consultarPerfil(Long id) {
        return vistaPerfil(usuarioActivo(id));
    }

    public PerfilCuenta guardarPerfil(Long id, String correo, PerfilUsuario perfil) {
        var usuario = usuarioActivo(id);
        var email = correo.trim().toLowerCase(java.util.Locale.ROOT);
        if (!usuario.getEmail().equalsIgnoreCase(email) && usuarioRepository.existsByEmail(email)) {
            throw new BadRequestException("Este correo ya está registrado.");
        }
        var anterior = usuario.getPerfil();
        usuario.setPerfil(new PerfilUsuario(perfil.nombre(), perfil.apellidos(),
                perfil.fechaNac() == null && anterior != null ? anterior.fechaNac() : perfil.fechaNac(),
                perfil.region(), perfil.comuna(), perfil.direccion(), perfil.telefono(),
                perfil.deporteFavorito(), perfil.avatar()));
        usuario.setNombre(String.join(" ", perfil.nombre().trim(), perfil.apellidos().trim()).trim());
        usuario.setEmail(email);
        return vistaPerfil(usuarioRepository.save(usuario));
    }

    private Usuario usuarioActivo(Long id) {
        return usuarioRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la cuenta activa."));
    }

    private PerfilCuenta vistaPerfil(Usuario usuario) {
        return new PerfilCuenta(mapToDTO(usuario), usuario.getPerfil());
    }

    public record PerfilCuenta(UsuarioResponseDTO cuenta, PerfilUsuario perfil) {}

    public void eliminarUsuario(Long id) {
        Usuario usuario = usuarioRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con ID: " + id));
        
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }


    public UsuarioResponseDTO actualizarUsuario(Long id, UsuarioRequestDTO request) {
        Usuario usuarioExistente = usuarioRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con ID: " + id));

        // Validar si intenta cambiar email/rut por uno ya ocupado por otro usuario
        if (!usuarioExistente.getEmail().equals(request.getEmail()) && usuarioRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("El email ya está registrado por otro usuario");
        }
        if (!usuarioExistente.getRut().equals(request.getRut()) && usuarioRepository.existsByRut(request.getRut())) {
            throw new BadRequestException("El RUT ya está registrado por otro usuario");
        }

        usuarioExistente.setNombre(request.getNombre());
        usuarioExistente.setEmail(request.getEmail());
        usuarioExistente.setRut(request.getRut());
        usuarioExistente.setTipoUsuario(request.getTipoUsuario());
        usuarioExistente.setRolUsuario(request.getRolUsuario());
        
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            usuarioExistente.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        return mapToDTO(usuarioRepository.save(usuarioExistente));
    }

    public UsuarioResponseDTO obtenerUsuarioPorEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con email: " + email));
        return mapToDTO(usuario);
    }

    public UsuarioResponseDTO obtenerUsuarioPorRut(String rut) {
        Usuario usuario = usuarioRepository.findByRutAndActivoTrue(rut)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con RUT: " + rut));
        return mapToDTO(usuario);
    }

    public UsuarioAuthDTO obtenerUsuarioParaAuth(String email) {
        Usuario usuario = usuarioRepository.findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario inactivo o no existente con email: " + email));

        return UsuarioAuthDTO.builder()
                .id(usuario.getId())
                .email(usuario.getEmail())
                .password(usuario.getPassword()) 
                .nombre(usuario.getNombre())
                .rolUsuario(usuario.getRolUsuario().name()) 
                .activo(usuario.isActivo())
                .build();
    }
    
    private UsuarioResponseDTO mapToDTO(Usuario usuario) {
        return UsuarioResponseDTO.builder()
                .id(usuario.getId())
                .rut(usuario.getRut())
                .nombre(usuario.getNombre())
                .email(usuario.getEmail())
                .tipoUsuario(usuario.getTipoUsuario())
                .rolUsuario(usuario.getRolUsuario())
                .activo(usuario.isActivo())   
                .build();
    }
    @org.springframework.transaction.annotation.Transactional
    public UsuarioResponseDTO cambiarRolOperativo(Long id, cl.municipalidad.usuarios.enums.RolUsuario rol) {
        var usuario = usuarioRepository.bloquearActivo(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (rol == cl.municipalidad.usuarios.enums.RolUsuario.ADMIN
                || usuario.getRolUsuario() == cl.municipalidad.usuarios.enums.RolUsuario.ADMIN) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Solo se pueden cambiar permisos operativos.");
        }
        usuario.setRolUsuario(rol);
        return mapToDTO(usuario);
    }
}

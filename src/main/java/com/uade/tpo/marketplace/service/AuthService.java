package com.uade.tpo.marketplace.service;

// 1. MODIFICAR EL IMPORT
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.uade.tpo.marketplace.dto.request.LoginRequest;
import com.uade.tpo.marketplace.dto.request.RegistroRequest;
import com.uade.tpo.marketplace.dto.response.UsuarioResponse;
import com.uade.tpo.marketplace.entity.Rol;
import com.uade.tpo.marketplace.entity.Usuario;
import com.uade.tpo.marketplace.exceptions.InvalidCredentialsException;
import com.uade.tpo.marketplace.exceptions.StateConflictException;
import com.uade.tpo.marketplace.repository.RolRepository;
import com.uade.tpo.marketplace.repository.UsuarioRepository;
import com.uade.tpo.marketplace.security.JwtService;

@Service
public class AuthService {

    private static final String ROL_POR_DEFECTO = "ROLE_USER";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarioRepository, RolRepository rolRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public UsuarioResponse registrar(RegistroRequest request) {
        String emailNormalizado = request.getEmail().trim().toLowerCase();
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new StateConflictException("Ya existe un usuario registrado con el email: " + emailNormalizado);
        }
        if (usuarioRepository.existsByUsername(request.getUsername())) {
            throw new StateConflictException("Ya existe un usuario registrado con el username: " + request.getUsername());
        }

        Usuario usuario = Usuario.builder()
                .username(request.getUsername())
                .nombre(request.getNombre())
                .apellido(request.getApellido())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        Rol rolPorDefecto = rolRepository.findByNombre(ROL_POR_DEFECTO)
                .orElseGet(() -> rolRepository.save(new Rol(ROL_POR_DEFECTO)));
        usuario.agregarRol(rolPorDefecto);

        Usuario guardado = usuarioRepository.save(usuario);
        return convertirAResponse(guardado, true);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse login(LoginRequest request) {
        String emailNormalizado = request.getEmail().trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByEmail(emailNormalizado)
                .orElseThrow(() -> new InvalidCredentialsException("Email o contraseña inválidos"));

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new InvalidCredentialsException("Email o contraseña inválidos");
        }

        return convertirAResponse(usuario, true);
    }

    private UsuarioResponse convertirAResponse(Usuario usuario, boolean incluirToken) {
        UsuarioResponse response = new UsuarioResponse();
        response.setId(usuario.getId());
        response.setUsername(usuario.getUsername());
        response.setNombre(usuario.getNombre());
        response.setApellido(usuario.getApellido());
        response.setEmail(usuario.getEmail());
        response.setRoles(usuario.getRoles().stream().map(Rol::getNombre).toList());
        if (incluirToken) {
            response.setToken(jwtService.generarToken(usuario));
        }
        return response;
    }
}
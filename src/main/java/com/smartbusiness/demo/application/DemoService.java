package com.smartbusiness.demo.application;

import com.smartbusiness.shared.infrastructure.security.JwtUtil;
import com.smartbusiness.usuario.domain.model.aggregates.Usuario;
import com.smartbusiness.usuario.domain.model.readmodels.SesionUsuario;
import com.smartbusiness.usuario.infrastructure.persistence.jpa.repositories.UsuarioRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

/**
 * Crea un usuario temporal con su propia bodega de ejemplo para cada visitante,
 * de modo que nadie vea ni modifique los datos de otro.
 */
@Service
@Profile("demo")
public class DemoService {

    /** Límite de visitantes guardados: al superarlo se borra el más antiguo. */
    static final int MAXIMO_VISITANTES = 40;

    private final UsuarioRepository usuarioRepository;
    private final DatosDemo datosDemo;
    private final JwtUtil jwtUtil;
    private final Deque<Long> visitantes = new ArrayDeque<>();

    public DemoService(UsuarioRepository usuarioRepository, DatosDemo datosDemo, JwtUtil jwtUtil) {
        this.usuarioRepository = usuarioRepository;
        this.datosDemo = datosDemo;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public synchronized SesionUsuario crearVisitante() {
        Usuario usuario = usuarioRepository.saveAndFlush(Usuario.builder()
                .nombre("Rosa Quispe")
                .email("demo-" + UUID.randomUUID() + "@smartbusiness.example")
                // No es un hash válido: a esta cuenta no se puede entrar con contraseña.
                .passwordHash("sin-acceso-por-contrasena")
                .build());
        datosDemo.crearPara(usuario.getIdUsuario());

        visitantes.addLast(usuario.getIdUsuario());
        while (visitantes.size() > MAXIMO_VISITANTES) {
            datosDemo.borrarDe(visitantes.removeFirst());
        }
        return new SesionUsuario(jwtUtil.generarToken(usuario.getIdUsuario(), usuario.getEmail()), usuario);
    }
}

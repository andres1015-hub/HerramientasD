package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Config.AdministradorInicial;
import com.example.ProyectoDesarrollo.DTO.RegistroRequest;
import com.example.ProyectoDesarrollo.DTO.UsuarioActualizarRequest;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import com.example.ProyectoDesarrollo.Services.CustomUserDetailsService;
import com.example.ProyectoDesarrollo.Services.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Registro, reglas de administración de cuentas y administrador inicial. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UsuarioServiceTests {

    @Autowired private UsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private CustomUserDetailsService userDetailsService;

    @AfterEach
    void limpiar() {
        SoportePruebas.cerrarSesion();
    }

    private static RegistroRequest registro(String dni, Usuario.Rol rol) {
        RegistroRequest datos = new RegistroRequest();
        datos.setDNI(dni);
        datos.setNombre("Ana");
        datos.setApellido("Quispe");
        datos.setDireccion("Jr. Las Flores 456, Lima");
        datos.setPassword("contrasena-segura");
        datos.setRol(rol);
        return datos;
    }

    @Test
    void registroCreaUnaCuentaActivaConContrasenaCifrada() {
        String dni = SoportePruebas.dniUnico();
        Usuario creado = usuarioService.registrar(registro(dni, Usuario.Rol.USER));

        assertEquals(Usuario.Estado.ACTIVO, creado.getEstado());
        assertEquals(Usuario.Rol.USER, creado.getRol());
        assertNotEquals("contrasena-segura", creado.getPassword());
        assertTrue(passwordEncoder.matches("contrasena-segura", creado.getPassword()));
    }

    @Test
    void elRegistroPublicoNoPermiteCrearAdministradores() {
        RegistroRequest datos = registro(SoportePruebas.dniUnico(), Usuario.Rol.ADMINISTRADOR);
        assertThrows(DatosInvalidosException.class, () -> usuarioService.registrar(datos));
    }

    @Test
    void elRegistroRechazaDniRepetido() {
        String dni = SoportePruebas.dniUnico();
        usuarioService.registrar(registro(dni, Usuario.Rol.PROVEEDOR));
        RegistroRequest repetido = registro(dni, Usuario.Rol.USER);
        assertThrows(ReglaNegocioException.class, () -> usuarioService.registrar(repetido));
    }

    @Test
    void unaCuentaInactivaNoPuedeIniciarSesion() {
        Usuario usuario = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.USER, Usuario.Estado.ACTIVO);
        Usuario admin = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.ADMINISTRADOR, Usuario.Estado.ACTIVO);
        SoportePruebas.autenticar(admin.getDNI(), "ADMINISTRADOR");

        usuarioService.cambiarEstado(usuario.getIdUsuarios(), Usuario.Estado.INACTIVO, admin.getDNI());

        assertThrows(DisabledException.class, () -> userDetailsService.loadUserByUsername(usuario.getDNI()));
    }

    @Test
    void noSePuedeQuitarElRolAlUltimoAdministradorActivo() {
        usuarioRepository.findByRol(Usuario.Rol.ADMINISTRADOR).forEach(u -> {
            u.setEstado(Usuario.Estado.INACTIVO);
            usuarioRepository.save(u);
        });
        Usuario unico = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.ADMINISTRADOR, Usuario.Estado.ACTIVO);
        String otroAdmin = SoportePruebas.dniUnico();
        SoportePruebas.autenticar(otroAdmin, "ADMINISTRADOR");

        UsuarioActualizarRequest cambio = new UsuarioActualizarRequest();
        cambio.setNombre("Prueba");
        cambio.setApellido("Automatica");
        cambio.setDireccion("Av. Pruebas 123, Lima");
        cambio.setRol(Usuario.Rol.USER);

        assertThrows(ReglaNegocioException.class,
                () -> usuarioService.actualizar(unico.getIdUsuarios(), cambio, otroAdmin));
    }

    @Test
    void administradorInicialSeCreaSoloSiNoHayNinguno() {
        usuarioRepository.findByRol(Usuario.Rol.ADMINISTRADOR).forEach(u -> {
            u.setEstado(Usuario.Estado.INACTIVO);
            usuarioRepository.save(u);
        });
        String dni = SoportePruebas.dniUnico();

        new AdministradorInicial(usuarioRepository, passwordEncoder, dni, "contrasena-inicial-123",
                "Admin", "Inicial", "Av. Central 1, Lima").run(null);

        Usuario admin = usuarioRepository.findByDNI(dni).orElseThrow();
        assertEquals(Usuario.Rol.ADMINISTRADOR, admin.getRol());
        assertEquals(Usuario.Estado.ACTIVO, admin.getEstado());
        assertTrue(passwordEncoder.matches("contrasena-inicial-123", admin.getPassword()));

        // Con un administrador activo ya existente no cambia nada.
        new AdministradorInicial(usuarioRepository, passwordEncoder, dni, "otra-contrasena-456",
                "Admin", "Inicial", "Av. Central 1, Lima").run(null);
        assertTrue(passwordEncoder.matches("contrasena-inicial-123",
                usuarioRepository.findByDNI(dni).orElseThrow().getPassword()));
    }

    @Test
    void administradorInicialRechazaContrasenasCortas() {
        usuarioRepository.findByRol(Usuario.Rol.ADMINISTRADOR).forEach(u -> {
            u.setEstado(Usuario.Estado.INACTIVO);
            usuarioRepository.save(u);
        });
        AdministradorInicial inicial = new AdministradorInicial(usuarioRepository, passwordEncoder,
                SoportePruebas.dniUnico(), "corta", "Admin", "Inicial", "Av. Central 1, Lima");
        assertThrows(IllegalStateException.class, () -> inicial.run(null));
    }
}

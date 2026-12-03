package com.example.ProyectoDesarrollo.Config;

import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el primer ADMINISTRADOR en cualquier perfil (también producción) cuando
 * todavía no existe ninguno activo. Los datos se leen de variables de entorno:
 * <ul>
 *     <li>ADMIN_INICIAL_DNI (8 dígitos)</li>
 *     <li>ADMIN_INICIAL_PASSWORD (12 a 100 caracteres)</li>
 *     <li>ADMIN_INICIAL_NOMBRE, ADMIN_INICIAL_APELLIDO, ADMIN_INICIAL_DIRECCION (opcionales)</li>
 * </ul>
 * Si ya hay un administrador activo no hace nada: nunca cambia contraseñas existentes.
 * Tras el primer arranque conviene quitar ADMIN_INICIAL_PASSWORD del entorno.
 */
@Component
public class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dni;
    private final String password;
    private final String nombre;
    private final String apellido;
    private final String direccion;

    public AdministradorInicial(UsuarioRepository usuarioRepository,
                                PasswordEncoder passwordEncoder,
                                @Value("${app.admin-inicial.dni:}") String dni,
                                @Value("${app.admin-inicial.password:}") String password,
                                @Value("${app.admin-inicial.nombre:Administrador}") String nombre,
                                @Value("${app.admin-inicial.apellido:Principal}") String apellido,
                                @Value("${app.admin-inicial.direccion:Dirección pendiente de registro}") String direccion) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.dni = dni == null ? "" : dni.trim();
        this.password = password == null ? "" : password;
        this.nombre = nombre;
        this.apellido = apellido;
        this.direccion = direccion;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarioRepository.countByRolAndEstado(Usuario.Rol.ADMINISTRADOR, Usuario.Estado.ACTIVO) > 0) {
            return;
        }
        if (dni.isEmpty() || password.isEmpty()) {
            log.warn("No hay ningún ADMINISTRADOR activo. Define ADMIN_INICIAL_DNI y ADMIN_INICIAL_PASSWORD "
                    + "y reinicia la aplicación para crear el primero.");
            return;
        }
        if (!dni.matches("\\d{8}")) {
            throw new IllegalStateException("ADMIN_INICIAL_DNI debe contener exactamente 8 dígitos");
        }
        if (password.length() < 12 || password.length() > 100) {
            throw new IllegalStateException("ADMIN_INICIAL_PASSWORD debe tener entre 12 y 100 caracteres");
        }

        Usuario admin = usuarioRepository.findByDNI(dni).orElseGet(Usuario::new);
        boolean existia = admin.getDNI() != null;
        if (!existia) {
            admin.setDNI(dni);
            admin.setNombre(nombre);
            admin.setApellido(apellido);
            admin.setDireccion(direccion);
        }
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRol(Usuario.Rol.ADMINISTRADOR);
        admin.setEstado(Usuario.Estado.ACTIVO);
        usuarioRepository.save(admin);

        log.info(existia
                ? "No había administradores activos: la cuenta con el DNI indicado se promovió a ADMINISTRADOR"
                : "Administrador inicial creado con el DNI indicado en ADMIN_INICIAL_DNI");
    }
}

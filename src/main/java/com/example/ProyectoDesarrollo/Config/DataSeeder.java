package com.example.ProyectoDesarrollo.Config;

import com.example.ProyectoDesarrollo.Models.DetallePackage;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.DetallePackageRepository;
import com.example.ProyectoDesarrollo.Repositories.PaqueteRepository;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
@Profile("demo")
public class DataSeeder {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Bean
    CommandLineRunner initData(UsuarioRepository ur,
                               ProductRepository pr,
                               PaqueteRepository par,
                               PasswordEncoder encoder,
                               DetallePackageRepository dr,
                               @Value("${DEMO_ADMIN_PASSWORD:}") String demoAdminPassword) {
        return args -> {
            validarPasswordDemo(demoAdminPassword);

            // Alta idempotente del usuario de demostración.
            Usuario u;
            if (ur.findByDNI("01234567").isEmpty()) {
                u = new Usuario();
                u.setNombre("Juan");
                u.setApelllido("Pérez");
                u.setDireccion("Jr. Ejemplo 456, Lima");
                u.setDNI("01234567");
                u.setPassword(encoder.encode(demoAdminPassword));
                u.setEstado(Usuario.Estado.ACTIVO);
                u.setRol(Usuario.Rol.ADMINISTRADOR);
                ur.save(u);
                log.info("Usuario de demostración insertado");
            } else {
                u = ur.findByDNI("01234567").orElseThrow();
                u.setPassword(encoder.encode(demoAdminPassword));
                ur.save(u);
                log.info("La cuenta de demostración ya existe");
            }

            // Carga paquetes y detalles solo cuando todavía no existen.
            if (dr.count() > 0) {
                log.info("Ya existen datos de paquetes; se omite la carga de demostración");
                return;
            }

            Producto p = new Producto();
            p.setNombre("Camiseta");
            p.setStock(50);
            p.setTipo("Ropa");
            p.setPrecio(new java.math.BigDecimal("25.50"));
            pr.save(p);

            Paquete paq = new Paquete();
            paq.setnPedido("PED-001");
            paq.setEstado(Paquete.Estado.Enviado);
            paq.setUsuario(u);
            par.save(paq);

            DetallePackage d = new DetallePackage();
            d.setPaquete(paq);
            d.setProducto(p);
            d.setCantidad(3);
            d.setDireccionEnvio(u.getDireccion());
            dr.save(d);

            log.info("Datos de demostración cargados correctamente");
        };
    }

    private static void validarPasswordDemo(String password) {
        if (password == null || password.length() < 12 || password.length() > 100) {
            throw new IllegalStateException(
                    "DEMO_ADMIN_PASSWORD debe tener entre 12 y 100 caracteres para activar el perfil demo");
        }
    }
}

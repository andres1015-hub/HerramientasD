package com.example.ProyectoDesarrollo.Controllers.API;

import com.example.ProyectoDesarrollo.Config.UrlPublica;
import com.example.ProyectoDesarrollo.DTO.DetallePackageResponse;
import com.example.ProyectoDesarrollo.DTO.DetalleQrRequest;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Services.DetallePackageService;
import com.example.ProyectoDesarrollo.Services.PaqueteService;
import com.example.ProyectoDesarrollo.Services.QRService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping({"/api/detalle", "/api/v1/detalle"})
@RequiredArgsConstructor
public class DetallePackageController {

    private final DetallePackageService service;
    private final QRService qrService;
    private final PaqueteService paqueteService;
    private final UrlPublica urlPublica;

    @PostMapping(value = "/qr", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    public ResponseEntity<DetallePackageResponse> escanearQR(
            @Valid @RequestBody DetalleQrRequest request, Principal principal) {
        if (principal == null) {
            throw new AuthenticationCredentialsNotFoundException("Debes iniciar sesión para escanear");
        }
        return ResponseEntity.ok(service.obtenerPorQR(request.getCodigoQR()));
    }


    @PostMapping(value = "/qr/recibir", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    public PaqueteResponse recibirPorQR(@Valid @RequestBody DetalleQrRequest request) {
        if (!Boolean.TRUE.equals(request.getConfirmado())) {
            throw new DatosInvalidosException("Confirma la recepción enviando \"confirmado\": true");
        }
        DetallePackageResponse detalle = service.obtenerPorQR(request.getCodigoQR());
        return paqueteService.cambiarEstado(detalle.getIdPaquete(), Paquete.Estado.Recibido, null);
    }


    @GetMapping("/qr")
    public DetallePackageResponse consultarQR(@RequestParam("codigo") String codigo) {
        return service.obtenerPorQR(codigo);
    }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    public ResponseEntity<byte[]> imagenQRPorId(@PathVariable @Positive Long id, Principal principal) {
        if (principal == null) {
            throw new AuthenticationCredentialsNotFoundException("Debes iniciar sesión para ver el QR");
        }
        DetallePackageResponse dto = service.obtenerPorId(id);
        // Enlace absoluto tomado de APP_URL_PUBLICA (nunca de Host/X-Forwarded-Host), para que
        // el QR también se abra con la cámara normal del móvil.
        String destino = urlPublica.enlaceRecepcion(dto.getIdPaquete());
        byte[] png = qrService.generarPNG(destino, 300, 300);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}

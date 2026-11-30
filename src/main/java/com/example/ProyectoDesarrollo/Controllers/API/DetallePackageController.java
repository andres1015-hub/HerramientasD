package com.example.ProyectoDesarrollo.Controllers.API;

import com.example.ProyectoDesarrollo.DTO.DetallePackageResponse;
import com.example.ProyectoDesarrollo.DTO.DetalleQrRequest;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.security.Principal;

@RestController
@RequestMapping("/api/detalle")
@RequiredArgsConstructor
public class DetallePackageController {

    private final DetallePackageService service;
    private final QRService qrService;
    private final PaqueteService paqueteService;

    @PostMapping(value = "/qr", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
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
        DetallePackageResponse detalle = service.obtenerPorQR(request.getCodigoQR());
        return paqueteService.cambiarEstado(detalle.getIdPaquete(), Paquete.Estado.Recibido, null);
    }


    @GetMapping("/qr")
    public DetallePackageResponse consultarQR(@RequestParam("codigo") String codigo) {
        return service.obtenerPorQR(codigo);
    }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    public ResponseEntity<byte[]> imagenQRPorId(@PathVariable @Positive Long id, Principal principal) {
        if (principal == null) {
            throw new AuthenticationCredentialsNotFoundException("Debes iniciar sesión para ver el QR");
        }
        DetallePackageResponse dto = service.obtenerPorId(id);
        String destino = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/operaciones/paquetes")
                .queryParam("detalle", dto.getIdPaquete())
                .build().toUriString();
        byte[] png = qrService.generarPNG(destino, 300, 300);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}

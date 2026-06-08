package com.transportes.guias.controller;

import com.transportes.guias.model.Guia;
import com.transportes.guias.service.GuiaService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/guias")
public class GuiaController {

    private final GuiaService guiaService;

    public GuiaController(GuiaService guiaService) {
        this.guiaService = guiaService;
    }

    @PostMapping("/crear")
    public ResponseEntity<Guia> crearGuia(
            @RequestParam("archivo") MultipartFile archivo,
            @RequestParam("fechaCarpeta") String fechaCarpeta,
            @RequestParam("transportista") String transportista) {
        try {
            Guia guiaTemporal = guiaService.crearGuiaTemporal(archivo.getOriginalFilename(), fechaCarpeta, transportista, archivo.getBytes());
            
            Guia guiaFinal = guiaService.subirAS3(guiaTemporal.getId());
            
            return new ResponseEntity<>(guiaFinal, HttpStatus.CREATED);
            
        } catch (Exception e) { 
            e.printStackTrace(); 
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/{id}/subir")
    public ResponseEntity<Guia> subirAS3(@PathVariable("id") Long id) {
        try {
            Guia guiaProcesada = guiaService.subirAS3(id);
            return ResponseEntity.ok(guiaProcesada);
        } catch (Exception e) {
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/{id}/descargar")
    public ResponseEntity<byte[]> descargarGuia(
            @PathVariable("id") Long id,
            @RequestHeader(value = "X-Auth-Token", required = true) String token) {
        
        if (!"TOKEN_PERMITIDO_2026".equals(token)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        try {
            byte[] data = guiaService.descargarDesdeS3(id);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "guia_despacho_" + id + ".pdf");
            return new ResponseEntity<>(data, headers, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<Guia> actualizarGuia(
            @PathVariable("id") Long id,
            @RequestParam("archivo") MultipartFile nuevoArchivo) {
        try {
            Guia guiaActualizada = guiaService.actualizarGuiaEnS3(id, nuevoArchivo.getBytes());
            return ResponseEntity.ok(guiaActualizada);
        } catch (Exception e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> eliminarGuia(@PathVariable("id") Long id) {
        try {
            guiaService.eliminarGuia(id);
            return ResponseEntity.ok("Guía con ID " + id + " eliminada correctamente.");
        } catch (Exception e) {
            return new ResponseEntity<>("Error al eliminar la guía: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/historial")
    public ResponseEntity<List<Guia>> consultarHistorial(
            @RequestParam("transportista") String transportista,
            @RequestParam("fechaCarpeta") String fechaCarpeta) {
        List<Guia> resultados = guiaService.buscarPorHistorial(transportista, fechaCarpeta);
        return ResponseEntity.ok(resultados);
    }
}
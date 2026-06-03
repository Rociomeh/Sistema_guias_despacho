package com.transportes.guias.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "guias")
public class Guia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombreArchivo;
    private String fechaCarpeta;  // Ejemplo: "20211" o "20261"
    private String transportista;
    private String rutaS3;
    private String estado;        // TEMPORAL_EFS, SUBIDO_S3
    private LocalDateTime fechaCreacion;

    public Guia() {}

    public Guia(String nombreArchivo, String fechaCarpeta, String transportista, String rutaS3, String estado) {
        this.nombreArchivo = nombreArchivo;
        this.fechaCarpeta = fechaCarpeta;
        this.transportista = transportista;
        this.rutaS3 = rutaS3;
        this.estado = estado;
        this.fechaCreacion = LocalDateTime.now();
    }

    // Getters y Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombreArchivo() { return nombreArchivo; }
    public void setNombreArchivo(String nombreArchivo) { this.nombreArchivo = nombreArchivo; }
    public String getFechaCarpeta() { return fechaCarpeta; }
    public void setFechaCarpeta(String fechaCarpeta) { this.fechaCarpeta = fechaCarpeta; }
    public String getTransportista() { return transportista; }
    public void setTransportista(String transportista) { this.transportista = transportista; }
    public String getRutaS3() { return rutaS3; }
    public void setRutaS3(String rutaS3) { this.rutaS3 = rutaS3; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
}
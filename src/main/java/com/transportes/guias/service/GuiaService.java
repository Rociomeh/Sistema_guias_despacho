package com.transportes.guias.service;

import com.transportes.guias.model.Guia;
import com.transportes.guias.repository.GuiaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Service
public class GuiaService {

    private final GuiaRepository guiaRepository;
    private final S3Client s3Client;

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    @Value("${efs.mount-path}")
    private String efsMountPath;

    public GuiaService(GuiaRepository guiaRepository, S3Client s3Client) {
        this.guiaRepository = guiaRepository;
        this.s3Client = s3Client;
    }

    // 1. Crear guía de despacho guardando temporalmente en Amazon EFS
    public Guia crearGuiaTemporal(String nombreArchivo, String fechaCarpeta, String transportista, byte[] contenido) throws IOException {
        // Asegurar que el directorio de montaje EFS existe
        Path directorioEfs = Paths.get(efsMountPath);
        if (!Files.exists(directorioEfs)) {
            Files.createDirectories(directorioEfs);
        }

        // Almacenar el archivo físicamente en EFS de forma local temporal
        Path rutaArchivoEfs = directorioEfs.resolve(nombreArchivo);
        Files.write(rutaArchivoEfs, contenido);

        // Estructura de ruta S3 requerida: /fecha/transportista/archivo
        String rutaS3Sugerida = "/" + fechaCarpeta + "/" + transportista + "/" + nombreArchivo;

        Guia nuevaGuia = new Guia(nombreArchivo, fechaCarpeta, transportista, rutaS3Sugerida, "TEMPORAL_EFS");
        return guiaRepository.save(nuevaGuia);
    }

    // 2. Subir automáticamente la guía guardada en EFS hacia AWS S3
    public Guia subirAS3(Long id) throws IOException {
        Guia guia = guiaRepository.findById(id).orElseThrow(() -> new RuntimeException("Guía no encontrada"));
        
        Path rutaArchivoEfs = Paths.get(efsMountPath).resolve(guia.getNombreArchivo());
        if (!Files.exists(rutaArchivoEfs)) {
            throw new RuntimeException("El archivo no se encuentra en el almacenamiento temporal EFS");
        }

        byte[] contenido = Files.readAllBytes(rutaArchivoEfs);
        
        // La clave del objeto S3 remueve la barra inicial para evitar carpetas vacías raíz en AWS
        String s3Key = guia.getRutaS3().substring(1);

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType("application/pdf")
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(contenido));

        // Eliminar del almacenamiento temporal EFS una vez subido con éxito
        Files.delete(rutaArchivoEfs);

        guia.setEstado("SUBIDO_S3");
        return guiaRepository.save(guia);
    }

    // 3. Descarga de archivos desde AWS S3
    public byte[] descargarDesdeS3(Long id) {
        Guia guia = guiaRepository.findById(id).orElseThrow(() -> new RuntimeException("Guía no encontrada"));
        String s3Key = guia.getRutaS3().substring(1);

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build();

        ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(getObjectRequest);
        return objectBytes.asByteArray();
    }

    // 4. Modificar o actualizar guías en AWS S3
    public Guia actualizarGuiaEnS3(Long id, byte[] nuevoContenido) {
        Guia guia = guiaRepository.findById(id).orElseThrow(() -> new RuntimeException("Guía no encontrada"));
        String s3Key = guia.getRutaS3().substring(1);

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType("application/pdf")
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(nuevoContenido));
        return guia;
    }

    // 5. Eliminar guías específicas tanto de S3 como de la BD
    public void eliminarGuia(Long id) {
        Guia guia = guiaRepository.findById(id).orElseThrow(() -> new RuntimeException("Guía no encontrada"));
        
        if ("SUBIDO_S3".equals(guia.getEstado())) {
            String s3Key = guia.getRutaS3().substring(1);
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .build();
            s3Client.deleteObject(deleteObjectRequest);
        } else {
            // Si seguía en EFS
            Path rutaArchivoEfs = Paths.get(efsMountPath).resolve(guia.getNombreArchivo());
            try {
                Files.deleteIfExists(rutaArchivoEfs);
            } catch (IOException ignored) {}
        }

        guiaRepository.delete(guia);
    }

    // 6. Consultar guías por transportista y fecha
    public List<Guia> buscarPorHistorial(String transportista, String fechaCarpeta) {
        return guiaRepository.findByTransportistaAndFechaCarpeta(transportista, fechaCarpeta);
    }
}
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

    public Guia crearGuiaTemporal(String nombreArchivo, String fechaCarpeta, String transportista, byte[] contenido) throws IOException {
        Path directorioEfs = Paths.get(efsMountPath);
        if (!Files.exists(directorioEfs)) {
            Files.createDirectories(directorioEfs);
        }

        Path rutaArchivoEfs = directorioEfs.resolve(nombreArchivo);
        Files.write(rutaArchivoEfs, contenido);

        String rutaS3Sugerida = "/" + fechaCarpeta + "/" + transportista + "/" + nombreArchivo;

        Guia nuevaGuia = new Guia(nombreArchivo, fechaCarpeta, transportista, rutaS3Sugerida, "TEMPORAL_EFS");
        return guiaRepository.save(nuevaGuia);
    }

    public Guia subirAS3(Long id) throws IOException {
        Guia guia = guiaRepository.findById(id).orElseThrow(() -> new RuntimeException("Guía no encontrada"));
        
        Path rutaArchivoEfs = Paths.get(efsMountPath).resolve(guia.getNombreArchivo());
        if (!Files.exists(rutaArchivoEfs)) {
            throw new RuntimeException("El archivo no se encuentra en el almacenamiento temporal EFS");
        }

        byte[] contenido = Files.readAllBytes(rutaArchivoEfs);
        
        String s3Key = guia.getRutaS3().substring(1);

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType("application/pdf")
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(contenido));

        Files.delete(rutaArchivoEfs);

        guia.setEstado("SUBIDO_S3");
        return guiaRepository.save(guia);
    }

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
            Path rutaArchivoEfs = Paths.get(efsMountPath).resolve(guia.getNombreArchivo());
            try {
                Files.deleteIfExists(rutaArchivoEfs);
            } catch (IOException ignored) {}
        }

        guiaRepository.delete(guia);
    }

    public List<Guia> buscarPorHistorial(String transportista, String fechaCarpeta) {
        return guiaRepository.findByTransportistaAndFechaCarpeta(transportista, fechaCarpeta);
    }
}
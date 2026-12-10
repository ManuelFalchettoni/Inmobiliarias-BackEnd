package com.manuel.zaguan_inmobiliarias.storage;

import com.manuel.zaguan_inmobiliarias.exception.property.photo.PhotoStorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

//Guarda las fotos en Supabase Storage por su API HTTP. Se usa con app.photos.storage=supabase.
//Existe porque el cliente de MinIO no acepta un endpoint con ruta, y el S3 de Supabase la lleva
//(/storage/v1/s3). Por HTTP no hace falta ninguna libreria: alcanza con el RestClient de Spring
//El bucket se crea desde el panel de Supabase y tiene que ser publico
@Component
@ConditionalOnProperty(name = "app.photos.storage", havingValue = "supabase")
public class SupabasePhotoStorage implements PhotoStorage {

    private final RestClient restClient;
    private final String bucket;
    private final String publicUrl;

    public SupabasePhotoStorage(@Value("${supabase.url}") String url,
                                @Value("${supabase.secret-key}") String secretKey,
                                @Value("${supabase.bucket:photos}") String bucket) {
        String baseUrl = url.trim().replaceAll("/+$", "");
        String key = secretKey.trim();
        this.bucket = bucket.trim();
        //Las fotos se ven sin clave: https://<ref>.supabase.co/storage/v1/object/public/<bucket>/<foto>
        this.publicUrl = baseUrl + "/storage/v1/object/public/" + this.bucket;

        //Con timeouts: una subida colgada no deja trabado el hilo del request
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        //La clave va en los dos headers, como la manda la libreria oficial de Supabase
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(baseUrl + "/storage/v1")
                .defaultHeader("apikey", key)
                .defaultHeader("Authorization", "Bearer " + key)
                .build();
    }

    @Override
    public String store(MultipartFile file) {
        String extension = PhotoFiles.validate(file);
        try {
            return upload(file.getBytes(), extension, file.getContentType());
        } catch (IOException e) {
            throw new PhotoStorageException("File could not be saved", e);
        }
    }

    @Override
    public String store(byte[] content, String extension, String contentType) {
        return upload(content, extension, contentType);
    }

    private String upload(byte[] content, String extension, String contentType) {
        String fileName = PhotoFiles.newName(extension);
        try {
            restClient.post()
                    .uri("/object/{bucket}/{name}", bucket, fileName)
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new PhotoStorageException("File could not be saved", e);
        }
        return fileName;
    }

    //Con el borrado por lista: si el archivo ya no esta, Supabase responde 200 con la lista vacia,
    //igual que MinIO, que tampoco da error
    @Override
    public void delete(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            restClient.method(HttpMethod.DELETE)
                    .uri("/object/{bucket}", bucket)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("prefixes", List.of(objectKey)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new PhotoStorageException("File could not be deleted", e);
        }
    }

    @Override
    public String urlOf(String objectKey) {
        return publicUrl + "/" + objectKey;
    }
}

package com.manuel.zaguan_inmobiliarias.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

//Solo con las fotos en MinIO (o un S3 sin ruta en la direccion, como R2). Con
//app.photos.storage=supabase el cliente no se crea: no acepta la direccion de Supabase
@Configuration
@ConditionalOnProperty(name = "app.photos.storage", havingValue = "minio", matchIfMissing = true)
public class MinioConfig {

    @Bean
    public MinioClient minioClient(@Value("${minio.url}") String url,
                                   @Value("${minio.user}") String user,
                                   @Value("${minio.password}") String password,
                                   @Value("${minio.region:}") String region) {
        MinioClient.Builder builder = MinioClient.builder()
                .endpoint(url)
                .credentials(user, password);
        //Con un S3 que no es MinIO (Cloudflare R2: "auto", Supabase: la region del proyecto) va
        //fija: sin ella el cliente la averigua con GetBucketLocation, que esos servicios no siempre aceptan
        if (region != null && !region.isBlank()) {
            builder.region(region.trim());
        }
        return builder.build();
    }
}

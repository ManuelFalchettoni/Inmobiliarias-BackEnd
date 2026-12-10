package com.manuel.zaguan_inmobiliarias.storage;

import com.manuel.zaguan_inmobiliarias.exception.property.photo.InvalidPhotoException;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;
import java.util.UUID;

//Lo que comparten MinioPhotoStorage y SupabasePhotoStorage: que archivos se aceptan y con que
//nombre se guardan. Asi los dos validan igual, sin importar donde terminan las fotos
final class PhotoFiles {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp");

    private PhotoFiles() {
    }

    //Devuelve la extension del archivo si se puede guardar; si no, tira InvalidPhotoException
    static String validate(MultipartFile file) {
        //1. El archivo tiene que venir con contenido
        if (file == null || file.isEmpty()) {
            throw new InvalidPhotoException("The file is empty");
        }

        //2. Extension permitida
        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED.contains(extension)) {
            throw new InvalidPhotoException("Invalid format: " + extension);
        }

        //3. El content-type tiene que ser de imagen: la extension la elige el cliente y se
        //puede renombrar cualquier archivo a .jpg. El bucket es de lectura publica, asi que lo
        //que entra se sirve tal cual
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new InvalidPhotoException("Invalid content type: " + contentType);
        }
        return extension;
    }

    //Nombre nuevo, sin relacion con el original
    static String newName(String extension) {
        return UUID.randomUUID() + "." + extension;
    }

    private static String extensionOf(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        return dot < 0 ? "" : originalFilename.substring(dot + 1).toLowerCase();
    }
}

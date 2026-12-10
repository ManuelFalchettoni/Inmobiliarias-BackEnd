package com.manuel.zaguan_inmobiliarias.storage;

import com.manuel.zaguan_inmobiliarias.exception.property.photo.InvalidPhotoException;
import com.manuel.zaguan_inmobiliarias.exception.property.photo.PhotoStorageException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

//Contra un servidor HTTP local que hace de Supabase: revisa que pedidos le llegan
class SupabasePhotoStorageTest {

    private record Received(String method, String path, String apikey, String authorization,
                            String contentType, byte[] body) {
    }

    private HttpServer server;
    private final List<Received> received = new ArrayList<>();
    private int status = 200;
    private SupabasePhotoStorage storage;
    private String baseUrl;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            received.add(new Received(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("apikey"),
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    exchange.getRequestBody().readAllBytes()));
            byte[] response = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        storage = new SupabasePhotoStorage(baseUrl + "/", "secret-key", "photos");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void storeUploadsTheFileToTheBucket() {
        byte[] content = {1, 2, 3};
        String objectKey = storage.store(new MockMultipartFile("file", "casa.JPG", "image/jpeg", content));

        assertTrue(objectKey.endsWith(".jpg"), objectKey);
        Received request = received.getFirst();
        assertEquals("POST", request.method());
        assertEquals("/storage/v1/object/photos/" + objectKey, request.path());
        assertEquals("secret-key", request.apikey());
        assertEquals("Bearer secret-key", request.authorization());
        assertEquals("image/jpeg", request.contentType());
        assertArrayEquals(content, request.body());
    }

    @Test
    void storeRejectsAFileThatIsNotAnImage() {
        MockMultipartFile file = new MockMultipartFile("file", "virus.jpg", "application/x-msdownload", new byte[]{1});

        assertThrows(InvalidPhotoException.class, () -> storage.store(file));
        assertTrue(received.isEmpty());
    }

    @Test
    void storeFailsWithPhotoStorageExceptionWhenSupabaseRejectsIt() {
        status = 403;

        assertThrows(PhotoStorageException.class, () -> storage.store(new byte[]{1}, "png", "image/png"));
    }

    @Test
    void deleteSendsTheKeyInTheList() {
        storage.delete("abc.jpg");

        Received request = received.getFirst();
        assertEquals("DELETE", request.method());
        assertEquals("/storage/v1/object/photos", request.path());
        assertEquals("{\"prefixes\":[\"abc.jpg\"]}", new String(request.body(), StandardCharsets.UTF_8));
    }

    @Test
    void urlOfPointsToThePublicBucket() {
        assertEquals(baseUrl + "/storage/v1/object/public/photos/abc.jpg", storage.urlOf("abc.jpg"));
    }
}

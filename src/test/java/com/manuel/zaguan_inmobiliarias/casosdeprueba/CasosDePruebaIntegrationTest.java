package com.manuel.zaguan_inmobiliarias.casosdeprueba;

import com.jayway.jsonpath.JsonPath;
import com.manuel.zaguan_inmobiliarias.entity.agency.Agency;
import com.manuel.zaguan_inmobiliarias.entity.property.Property;
import com.manuel.zaguan_inmobiliarias.entity.property.price.PropertyPrice;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.enums.Currency;
import com.manuel.zaguan_inmobiliarias.enums.agency.AgencyStatus;
import com.manuel.zaguan_inmobiliarias.enums.property.OperationType;
import com.manuel.zaguan_inmobiliarias.enums.property.PropertyCondition;
import com.manuel.zaguan_inmobiliarias.enums.property.PropertyOccupancy;
import com.manuel.zaguan_inmobiliarias.enums.property.PropertyType;
import com.manuel.zaguan_inmobiliarias.enums.user.UserRol;
import com.manuel.zaguan_inmobiliarias.repository.agency.JpaAgencyRepository;
import com.manuel.zaguan_inmobiliarias.repository.property.JpaPropertyRepository;
import com.manuel.zaguan_inmobiliarias.repository.user.JpaUserRepository;
import com.manuel.zaguan_inmobiliarias.service.jwt.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

//Casos de prueba de la seccion 10 del documento (CP01 a CP13), ejecutados de punta a punta:
//controlador -> servicio -> repositorio -> MySQL (y MinIO para las fotos).
//Corre contra los contenedores del docker-compose, pero en una base aparte (zaguan_test) que se
//vacia y se arma de nuevo en cada ejecucion, asi no toca los datos de desarrollo. Las fotos van a
//un bucket aparte (photos-test).
//El esquema lo arman las migraciones de Flyway, como en produccion, y Hibernate lo valida: si una
//entidad cambia sin su script V<n>__, este test falla
//Lo que devolvio el sistema en cada caso se escribe en target/casos-de-prueba-resultados.txt
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3307/zaguan_test?createDatabaseIfNotExist=true&serverTimezone=America/Argentina/Buenos_Aires",
        "spring.datasource.username=root",
        "spring.datasource.password=root",
        //clean borra todo lo de zaguan_test antes de migrar (ver FreshSchema). Apagado por defecto
        //porque en cualquier otra base borraria los datos
        "spring.flyway.clean-disabled=false",
        "spring.jpa.show-sql=false",
        "spring.docker.compose.enabled=false",
        "app.seed.enabled=false",
        "minio.bucket=photos-test"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CasosDePruebaIntegrationTest {

    //Base vacia en cada corrida: borra lo que dejo la anterior y corre las migraciones desde V1
    @TestConfiguration
    static class FreshSchema {
        @Bean
        FlywayMigrationStrategy cleanThenMigrate() {
            return flyway -> {
                flyway.clean();
                flyway.migrate();
            };
        }
    }

    private static final int MB = 1024 * 1024;

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JpaAgencyRepository agencyRepository;
    @Autowired private JpaUserRepository userRepository;
    @Autowired private JpaPropertyRepository propertyRepository;

    @LocalServerPort private int port;
    @Value("${jwt.secret}") private String jwtSecret;

    private final Map<String, String> resultados = new LinkedHashMap<>();
    private final HttpClient http = HttpClient.newHttpClient();

    private Long agencyId;
    private User owner;
    private User agent;
    private User agent2;
    private Cookie ownerCookie;
    private Cookie agentCookie;

    //Datos que comparten los casos
    private Long soarezId;
    private Long peopleId;
    private Long photosPropertyId;

    @BeforeAll
    void setUp() {
        Agency agency = new Agency();
        agency.setCuit("30-71234567-8");
        agency.setCompanyName("Zaguan Test SRL");
        agency.setPublicName("Zaguan Test");
        agency.setEmail("test@zaguan.com");
        agency.setPhoneNumber("2346400000");
        agency.setAddress("Av. Ceballos 100, Chivilcoy");
        agency.setActive(true);
        agency.setStatus(AgencyStatus.VERIFY);
        agencyId = agencyRepository.save(agency).getId();

        owner = saveUser("Dueño Prueba", "owner@zaguan.com", "2346411111", UserRol.AGENCY);
        agent = saveUser("Agente Prueba", "agent@zaguan.com", "2346422222", UserRol.AGENT);
        agent2 = saveUser("Agente Agenda", "agent2@zaguan.com", "2346433333", UserRol.AGENT);

        ownerCookie = cookieOf(owner);
        agentCookie = cookieOf(agent);
    }

    @AfterAll
    void writeResults() throws Exception {
        StringBuilder sb = new StringBuilder();
        resultados.forEach((cp, r) -> sb.append(cp).append(" | ").append(r).append(System.lineSeparator()));
        Path out = Path.of("target", "casos-de-prueba-resultados.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
        System.out.println("===== RESULTADOS =====\n" + sb);
    }

    // ---------------------------------------------------------------- CU01

    @Test @Order(1)
    void cp01_registrarInmuebleValido() throws Exception {
        soarezId = createProperty("Av. Soarez 450", "HOUSE", "Chivilcoy", 4);
        peopleId = id(send(post("/api/people").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content(personJson("Juan Pérez", "28456123", "juan.perez@mail.com")), 201));

        send(post("/api/property_owners").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"propertyId\":" + soarezId + ",\"peopleId\":" + peopleId + ",\"comments\":\"Propietario único\"}"), 201);
        send(post("/api/properties/" + soarezId + "/prices").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"operationType\":\"SALE\",\"currency\":\"USD\",\"amount\":95000}"), 201);

        HttpResponse<String> upload = uploadPhotos(soarezId, List.of(
                jpg("frente.jpg", 2 * MB), jpg("living.jpg", 2 * MB), jpg("patio.jpg", 2 * MB)));
        assertEquals(201, upload.statusCode());

        String property = body(send(get("/api/properties/" + soarezId).cookie(ownerCookie), 200));
        boolean active = JsonPath.read(property, "$.active");
        List<Object> photos = JsonPath.read(property, "$.photos");
        List<Integer> amounts = JsonPath.read(property, "$.prices[*].amount");
        String owners = body(send(get("/api/property_owners?size=50").cookie(ownerCookie), 200));
        List<Integer> ownerProps = JsonPath.read(owners, "$.content[*].propertyId");
        String search = body(send(get("/api/properties/search?address=soarez").cookie(ownerCookie), 200));
        List<Integer> found = JsonPath.read(search, "$.content[*].id");

        assertTrue(active);
        assertEquals(3, photos.size());
        assertEquals(1, amounts.size());
        assertTrue(ownerProps.contains(soarezId.intValue()));
        assertTrue(found.contains(soarezId.intValue()));

        record("CP01", "201 Created. Inmueble id " + soarezId + " activo, propietario DNI 28456123 asociado, precio venta USD 95.000, 3 fotos guardadas en MinIO; aparece en la búsqueda por dirección");
    }

    @Test @Order(2)
    void cp02_datosObligatoriosFaltantes() throws Exception {
        long before = propertyRepository.count();
        String json = "{\"address\":\"\",\"type\":null,\"province\":\"Buenos Aires\",\"city\":\"Chivilcoy\","
                + "\"agencyId\":" + agencyId + ",\"rooms\":3,\"size\":90,\"condition\":\"GOOD\",\"occupancy\":\"VACANT\"}";
        MvcResult r = send(post("/api/properties").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON).content(json), 400);
        String message = JsonPath.read(body(r), "$.message");

        assertTrue(message.contains("address"));
        assertTrue(message.contains("type"));
        assertEquals(before, propertyRepository.count());

        record("CP02", "400 Bad Request; no se guardó nada. Mensaje: \"" + message + "\"");
    }

    @Test @Order(3)
    void cp03_precioDuplicado() throws Exception {
        MvcResult r = send(post("/api/properties/" + soarezId + "/prices").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"operationType\":\"SALE\",\"currency\":\"USD\",\"amount\":90000}"), 409);
        String message = JsonPath.read(body(r), "$.message");
        String prices = body(send(get("/api/properties/" + soarezId + "/prices").cookie(ownerCookie), 200));
        List<Number> amounts = JsonPath.read(prices, "$..amount");

        assertEquals(1, amounts.size());
        assertEquals(0, new BigDecimal(amounts.get(0).toString()).compareTo(new BigDecimal("95000")));

        record("CP03", "409 Conflict; se mantiene solo el precio de USD 95.000. Mensaje: \"" + message + "\"");
    }

    @Test @Order(4)
    void cp04a_limiteValidoDeFotos() throws Exception {
        photosPropertyId = createProperty("Calle 25 de Mayo 120", "HOUSE", "Chivilcoy", 3);
        List<FilePart> files = new ArrayList<>();
        for (int i = 1; i <= 19; i++) {
            files.add(jpg("foto" + i + ".jpg", 100 * 1024));
        }
        files.add(jpg("foto20-5MB.jpg", 5 * MB));

        HttpResponse<String> r = uploadPhotos(photosPropertyId, files);
        assertEquals(201, r.statusCode());
        List<Object> saved = JsonPath.read(r.body(), "$");
        assertEquals(20, saved.size());

        record("CP04a", "201 Created; se guardaron las 20 fotos, incluida la de exactamente 5 MB");
    }

    @Test @Order(5)
    void cp04b_fotosInvalidas() throws Exception {
        //Foto 21 sobre el inmueble que ya tiene 20
        HttpResponse<String> foto21 = uploadPhotos(photosPropertyId, List.of(jpg("foto21.jpg", 100 * 1024)));
        assertEquals(409, foto21.statusCode());
        String msg21 = JsonPath.read(foto21.body(), "$.message");

        Long otherId = createProperty("Calle Moreno 300", "HOUSE", "Chivilcoy", 3);
        //Foto de 6 MB
        HttpResponse<String> big = uploadPhotos(otherId, List.of(jpg("grande.jpg", 6 * MB)));
        assertEquals(413, big.statusCode());
        String msgBig = JsonPath.read(big.body(), "$.message");
        //Archivo PDF
        HttpResponse<String> pdf = uploadPhotos(otherId, List.of(new FilePart("documento.pdf", "application/pdf", new byte[2048])));
        assertEquals(400, pdf.statusCode());
        String msgPdf = JsonPath.read(pdf.body(), "$.message");

        //El resto se guarda: las fotos validas se suben aparte del archivo rechazado
        HttpResponse<String> valid = uploadPhotos(otherId, List.of(jpg("valida.jpg", 100 * 1024)));
        assertEquals(201, valid.statusCode());

        int photos20 = ((List<?>) JsonPath.read(body(send(get("/api/properties/" + photosPropertyId).cookie(ownerCookie), 200)), "$.photos")).size();
        int photosOther = ((List<?>) JsonPath.read(body(send(get("/api/properties/" + otherId).cookie(ownerCookie), 200)), "$.photos")).size();
        assertEquals(20, photos20);
        assertEquals(1, photosOther);

        //Mismo pedido con una valida y una invalida juntas: se observa que pasa con la valida
        HttpResponse<String> mixed = uploadPhotos(otherId, List.of(jpg("otra.jpg", 100 * 1024),
                new FilePart("documento.pdf", "application/pdf", new byte[2048])));
        int afterMixed = ((List<?>) JsonPath.read(body(send(get("/api/properties/" + otherId).cookie(ownerCookie), 200)), "$.photos")).size();

        record("CP04b", "Foto 21: 409 \"" + msg21 + "\"; 6 MB: 413 \"" + msgBig + "\"; PDF: 400 \"" + msgPdf
                + "\"; la foto válida subida aparte se guardó (201). Valida+PDF en el mismo pedido: "
                + mixed.statusCode() + ", fotos guardadas después = " + afterMixed + " (se rechaza el pedido entero)");
    }

    // ---------------------------------------------------------------- CU02

    @Test @Order(6)
    void cp05_busquedaConFiltros() throws Exception {
        Long match1 = createProperty("Av. Sarmiento 10 2B", "APARTMENT", "Chivilcoy", 2);
        Long match2 = createProperty("Calle Pellegrini 55 1A", "APARTMENT", "CHIVILCOY", 2);
        Long threeRooms = createProperty("Calle Rivadavia 80 3C", "APARTMENT", "Chivilcoy", 3);
        Long house = createProperty("Calle Frías 12", "HOUSE", "Chivilcoy", 2);
        Long otherCity = createProperty("Calle Mitre 200 4D", "APARTMENT", "Bragado", 2);
        Long inactive = createProperty("Calle Belgrano 9 5E", "APARTMENT", "Chivilcoy", 2);
        send(delete("/api/properties/" + inactive).cookie(ownerCookie), 204);

        String r = body(send(get("/api/properties/search?type=APARTMENT&city=chivilcoy&minRooms=2&maxRooms=2").cookie(ownerCookie), 200));
        List<Integer> ids = JsonPath.read(r, "$.content[*].id");
        String accented = body(send(get("/api/properties/search?type=APARTMENT&city=chivílcoy&minRooms=2&maxRooms=2").cookie(ownerCookie), 200));
        List<Integer> idsAccented = JsonPath.read(accented, "$.content[*].id");
        Integer size = JsonPath.read(r, "$.size");

        assertEquals(2, ids.size());
        assertTrue(ids.containsAll(List.of(match1.intValue(), match2.intValue())));
        for (Long excluded : List.of(threeRooms, house, otherCity, inactive)) {
            assertFalse(ids.contains(excluded.intValue()));
        }
        assertEquals(ids.size(), idsAccented.size());

        record("CP05", "200 OK, página de " + size + " registros con " + ids.size()
                + " resultados: solo los departamentos activos de 2 ambientes en Chivilcoy (se encontró \"CHIVILCOY\" buscando \"chivilcoy\" y también buscando \"chivílcoy\"); se excluyeron el de 3 ambientes, la casa, el de otra ciudad y el dado de baja");
    }

    @Test @Order(7)
    void cp06_busquedaSinResultados() throws Exception {
        String r = body(send(get("/api/properties/search?type=COMMERCIAL_SPACE&city=Chivilcoy&minRooms=8&maxRooms=8").cookie(ownerCookie), 200));
        List<Object> content = JsonPath.read(r, "$.content");
        Integer total = JsonPath.read(r, "$.totalElements");

        assertTrue(content.isEmpty());
        assertEquals(0, total);

        record("CP06", "200 OK con lista vacía (totalElements = 0), que la interfaz muestra como «no hay resultados»; sin errores");
    }

    // ---------------------------------------------------------------- CU05

    @Test @Order(8)
    void cp07_personaRepetida() throws Exception {
        long before = countPeople();
        MvcResult r = send(post("/api/people").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content(personJson("Juan Pérez Bis", "28456123", "otro@mail.com")), 409);
        String message = JsonPath.read(body(r), "$.message");

        assertEquals(before, countPeople());

        record("CP07", "409 Conflict; no se creó la persona. Mensaje: \"" + message + "\"");
    }

    // ---------------------------------------------------------------- CU03

    @Test @Order(9)
    void cp08_registrarInteresado() throws Exception {
        Long interesado = id(send(post("/api/people").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON)
                .content(personJson("María Gómez", "30111222", "maria.gomez@mail.com")), 201));
        MvcResult r = send(post("/api/crm_properties").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content(leadJson(soarezId, interesado, agent.getId(), "NEW")), 201);
        Long leadId = id(r);
        String stage = JsonPath.read(body(r), "$.stage");

        String agenda = body(send(get("/api/crm_alerts/agenda?userId=" + agent.getId() + "&includeWithoutAlerts=true").cookie(agentCookie), 200));
        List<Integer> leads = JsonPath.read(agenda, "$.content[*].id");

        assertEquals("NEW", stage);
        assertTrue(leads.contains(leadId.intValue()));

        record("CP08", "201 Created; consulta id " + leadId + " en etapa NEW («Nueva») y aparece en la agenda del agente asignado");
    }

    @Test @Order(10)
    void cp09_interesadoSobreInmuebleDadoDeBaja() throws Exception {
        Long baja = createProperty("Calle Lavalle 77", "HOUSE", "Chivilcoy", 3);
        send(delete("/api/properties/" + baja).cookie(ownerCookie), 204);

        MvcResult r = send(post("/api/crm_properties").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content(leadJson(baja, peopleId, agent.getId(), "NEW")), 404);
        String message = JsonPath.read(body(r), "$.message");

        record("CP09", "404 Not Found; no se creó la consulta. Mensaje: \"" + message + "\"");
    }

    // ---------------------------------------------------------------- CU08

    @Test @Order(11)
    void cp10_registrarOfertaValida() throws Exception {
        Long leadId = id(send(post("/api/crm_properties").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content(leadJson(soarezId, peopleId, agent.getId(), "VISITED")), 201));

        //Mismos pedidos que hace el frontend al registrar una oferta (registerOffer en services/crm.js)
        MvcResult offer = send(post("/api/crm_properties/" + leadId + "/offers").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":88000,\"currency\":\"USD\",\"status\":\"PENDING\"}"), 201);
        send(post("/api/crm_properties/" + leadId + "/history").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + agent.getId() + ",\"type\":\"OFFER\",\"comments\":\"Oferta de USD 88.000\"}"), 201);
        send(put("/api/crm_properties/" + leadId).cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content(leadJson(soarezId, peopleId, agent.getId(), "NEGOTIATING")), 200);
        send(post("/api/crm_properties/" + leadId + "/history").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + agent.getId() + ",\"type\":\"STAGE_CHANGE\",\"comments\":\"Visitado → Negociación\"}"), 201);

        String offerStatus = JsonPath.read(body(offer), "$.status");
        String lead = body(send(get("/api/crm_properties/" + leadId).cookie(agentCookie), 200));
        String history = body(send(get("/api/crm_properties/" + leadId + "/history").cookie(agentCookie), 200));
        List<String> events = JsonPath.read(history, "$..type");

        assertEquals("PENDING", offerStatus);
        assertEquals("NEGOTIATING", JsonPath.read(lead, "$.stage"));
        assertTrue(events.contains("OFFER"));
        assertTrue(events.contains("STAGE_CHANGE"));

        record("CP10", "201 Created; oferta USD 88.000 en estado PENDING, la consulta pasó de VISITED a NEGOTIATING y el historial registra los eventos OFFER y STAGE_CHANGE");
    }

    @Test @Order(12)
    void cp10b_ofertaConMontoInvalido() throws Exception {
        Long leadId = id(send(post("/api/crm_properties").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content(leadJson(soarezId, peopleId, agent.getId(), "VISITED")), 201));
        String url = "/api/crm_properties/" + leadId + "/offers";

        String m0 = JsonPath.read(body(send(post(url).cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0,\"currency\":\"USD\",\"status\":\"PENDING\"}"), 400)), "$.message");
        String mNeg = JsonPath.read(body(send(post(url).cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":-500,\"currency\":\"USD\",\"status\":\"PENDING\"}"), 400)), "$.message");
        String mCur = JsonPath.read(body(send(post(url).cookie(agentCookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":88000,\"status\":\"PENDING\"}"), 400)), "$.message");
        List<Object> offers = JsonPath.read(body(send(get(url).cookie(agentCookie), 200)), "$..id");

        assertTrue(offers.isEmpty());

        record("CP10b", "Los tres pedidos: 400 Bad Request y no se guardó ninguna oferta. Monto 0 y -500: \"" + m0
                + "\"; sin moneda: \"" + mCur + "\"");
        assertEquals(m0, mNeg);
    }

    // ---------------------------------------------------------------- CU10

    @Test @Order(13)
    void cp11_agendaOrdenadaPorFecha() throws Exception {
        Cookie agent2Cookie = cookieOf(agent2);
        LocalDate today = LocalDate.now();
        //Mismas distancias que 20/11, 18/11 y 25/11 vistos desde el 17/11
        LocalDateTime d20 = today.plusDays(3).atTime(10, 0);
        LocalDateTime d18 = today.plusDays(1).atTime(10, 0);
        LocalDateTime d25 = today.plusDays(8).atTime(10, 0);

        for (LocalDateTime date : List.of(d20, d18, d25)) {
            Long leadId = id(send(post("/api/crm_properties").cookie(agent2Cookie).contentType(MediaType.APPLICATION_JSON)
                    .content(leadJson(soarezId, peopleId, agent2.getId(), "CONTACTED")), 201));
            send(post("/api/crm_properties/" + leadId + "/alerts").cookie(agent2Cookie).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"userId\":" + agent2.getId() + ",\"message\":\"Llamar\",\"alertDate\":\"" + date + "\"}"), 201);
        }

        String agenda = body(send(get("/api/crm_alerts/agenda?userId=" + agent2.getId()).cookie(agent2Cookie), 200));
        List<String> dates = JsonPath.read(agenda, "$.content[*].nextAlert.alertDate");

        assertEquals(3, dates.size());
        assertEquals(d18, LocalDateTime.parse(dates.get(0)));
        assertEquals(d20, LocalDateTime.parse(dates.get(1)));
        assertEquals(d25, LocalDateTime.parse(dates.get(2)));

        record("CP11", "200 OK; cargados en orden " + d20.toLocalDate() + ", " + d18.toLocalDate() + ", " + d25.toLocalDate()
                + " y la agenda los devolvió " + dates.get(0).substring(0, 10) + ", " + dates.get(1).substring(0, 10) + ", " + dates.get(2).substring(0, 10));
    }

    // ---------------------------------------------------------------- RNF seguridad

    @Test @Order(14)
    void cp12_accesoSegunRol() throws Exception {
        long before = userRepository.count();
        String json = "{\"name\":\"Nuevo Agente\",\"email\":\"nuevo@zaguan.com\",\"password\":\"clave12345\","
                + "\"phoneNumber\":\"2346444444\",\"rol\":\"AGENT\",\"agencyId\":" + agencyId + "}";
        send(post("/api/users").cookie(agentCookie).contentType(MediaType.APPLICATION_JSON).content(json), 403);
        assertEquals(before, userRepository.count());

        //Control: el mismo pedido hecho por el dueño si se acepta
        send(post("/api/users").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON).content(json), 201);

        record("CP12", "403 Forbidden con rol agente y no se creó el usuario; el mismo pedido hecho por el dueño respondió 201");
    }

    @Test @Order(15)
    void cp12b_accesoSinSesion() throws Exception {
        MvcResult noToken = send(get("/api/properties"), 401);
        String expired = Jwts.builder()
                .subject(owner.getEmail())
                .claim("role", "AGENCY").claim("userId", owner.getId()).claim("username", owner.getName())
                .issuedAt(new Date(System.currentTimeMillis() - 2 * 86_400_000L))
                .expiration(new Date(System.currentTimeMillis() - 86_400_000L))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes()))
                .compact();
        MvcResult expiredToken = send(get("/api/properties").cookie(new Cookie("token", expired)), 401);

        assertEquals("", noToken.getResponse().getContentAsString());
        assertEquals("", expiredToken.getResponse().getContentAsString());

        record("CP12b", "401 Unauthorized en los dos casos (sin token y con token vencido), con cuerpo vacío: no se devolvieron datos");
    }

    // ---------------------------------------------------------------- RNF02 rendimiento

    @Test @Order(16)
    void cp13_rendimientoDeBusqueda() throws Exception {
        String[] cities = {"Chivilcoy", "Bragado", "Mercedes", "Suipacha", "Alberti", "Navarro", "Chacabuco", "25 de Mayo"};
        PropertyType[] types = PropertyType.values();
        Random random = new Random(42);
        List<Property> batch = new ArrayList<>();
        int total = 5000;
        for (int i = 0; i < total; i++) {
            Property p = new Property();
            p.setAddress("Calle " + (i + 1000) + " " + UUID.randomUUID().toString().substring(0, 6));
            p.setActive(true);
            p.setType(types[random.nextInt(types.length)]);
            p.setProvince("Buenos Aires");
            p.setCity(cities[random.nextInt(cities.length)]);
            p.setAgencyId(agencyId);
            p.setRooms(1 + random.nextInt(6));
            p.setSize(40 + random.nextInt(300));
            p.setCondition(PropertyCondition.GOOD);
            p.setOccupancy(PropertyOccupancy.VACANT);
            PropertyPrice price = new PropertyPrice();
            price.setOperationType(OperationType.SALE);
            price.setCurrency(Currency.USD);
            price.setAmount(BigDecimal.valueOf(30_000 + random.nextInt(250_000)));
            price.setProperty(p);
            p.getPrices().add(price);
            batch.add(p);
        }
        propertyRepository.saveAll(batch);
        long cartera = propertyRepository.count();

        String token = jwtService.generateToken(owner, false);
        String[] queries = {
                "/api/properties/search?type=APARTMENT&city=chivilcoy&minRooms=2&maxRooms=2",
                "/api/properties/search?operationType=SALE&currency=USD&minPrice=50000&maxPrice=150000&sort=price,asc",
                "/api/properties/search?city=a&minRooms=3&size=100",
                "/api/properties?size=100"
        };
        //Una vuelta de calentamiento: la primera llamada incluye la carga de clases de la JVM
        for (String q : queries) {
            getHttp(q, token);
        }
        long worst = 0;
        StringBuilder detail = new StringBuilder();
        for (String q : queries) {
            long best = Long.MAX_VALUE;
            long max = 0;
            for (int i = 0; i < 5; i++) {
                long start = System.nanoTime();
                HttpResponse<String> r = getHttp(q, token);
                long ms = (System.nanoTime() - start) / 1_000_000;
                assertEquals(200, r.statusCode());
                best = Math.min(best, ms);
                max = Math.max(max, ms);
            }
            worst = Math.max(worst, max);
            detail.append(max).append(" ms; ");
        }

        assertTrue(worst < 2000, "Una busqueda tardo " + worst + " ms");

        record("CP13", "Cartera de " + cartera + " inmuebles. Peor tiempo de respuesta en 5 repeticiones de 4 búsquedas/listados: "
                + worst + " ms (por consulta: " + detail.toString().trim() + ")");
    }

    // ---------------------------------------------------------------- registro con codigo de inmobiliaria

    @Test @Order(17)
    void registroSinCodigoValidoNoCreaLaCuenta() throws Exception {
        long before = userRepository.count();

        send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("Sin Codigo", "sincodigo@zaguan.com", "2346466661", "")), 400);
        MvcResult wrong = send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("Codigo Malo", "codigomalo@zaguan.com", "2346466662", "NOEXISTE")), 400);

        assertEquals("Invalid agency code", JsonPath.read(body(wrong), "$.message"));
        assertEquals(before, userRepository.count());
    }

    @Test @Order(18)
    void registroConCodigoEntraComoAgenteDeLaInmobiliaria() throws Exception {
        //El agente ve el codigo de su inmobiliaria
        String code = JsonPath.read(body(send(get("/api/agencies/" + agencyId).cookie(agentCookie), 200)), "$.registrationCode");

        //Como lo tipearia una persona: minusculas y espacios
        MvcResult r = send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("Agente Registrado", "registrado@zaguan.com", "2346466663",
                        " " + code.toLowerCase() + " ")), 201);

        assertEquals("AGENT", JsonPath.read(body(r), "$.rol"));
        assertEquals(agencyId, ((Number) JsonPath.read(body(r), "$.agencyId")).longValue());
    }

    @Test @Order(19)
    void cambiarElCodigoInvalidaElAnterior() throws Exception {
        String old = agencyRepository.findById(agencyId).orElseThrow().getRegistrationCode();

        //Un agente no lo cambia
        send(MockMvcRequestBuilders.patch("/api/agencies/" + agencyId + "/registration-code").cookie(agentCookie), 403);

        String fresh = JsonPath.read(body(send(MockMvcRequestBuilders.patch("/api/agencies/" + agencyId + "/registration-code")
                .cookie(ownerCookie), 200)), "$.registrationCode");
        assertFalse(old.equals(fresh));

        send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("Codigo Viejo", "codigoviejo@zaguan.com", "2346466664", old)), 400);
        send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("Codigo Nuevo", "codigonuevo@zaguan.com", "2346466665", fresh)), 201);
    }

    // ---------------------------------------------------------------- alta de inmobiliarias desde la web

    //El mail a Zaguan sale por el SMTP del docker-compose (Mailpit) y el link se lee de su API
    @Test @Order(20)
    void altaDesdeLaWebEsperaLaVerificacionYSeApruebaDesdeElMail() throws Exception {
        String company = "Alta Web " + suffix();
        send(post("/api/agency-signup-requests").contentType(MediaType.APPLICATION_JSON)
                .content(signupJson(company, "30-70000222-1", "AltaWeb@Inmo.com", "2346477771", "Calle Alta 101")), 204);

        Agency pending = agencyRepository.findByCompanyName(company).orElseThrow();
        assertEquals(AgencyStatus.PENDING, pending.getStatus());
        assertTrue(pending.isAwaitingSignupApproval());

        //El email se guarda en minusculas; la contraseña esta bien pero todavia no puede entrar
        MvcResult blocked = send(login("altaweb@inmo.com"), 403);
        assertEquals("Your agency is pending verification", JsonPath.read(body(blocked), "$.message"));

        //Los mismos datos otra vez: 409, no se duplica
        send(post("/api/agency-signup-requests").contentType(MediaType.APPLICATION_JSON)
                .content(signupJson(company, "30-70000222-1", "altaweb@inmo.com", "2346477771", "Calle Alta 101")), 409);

        String token = reviewTokenFromMail(company);

        //Abrir el link solo muestra los datos: no aprueba nada
        MvcResult page = send(get("/api/agency-signup-requests/review").param("token", token), 200);
        assertTrue(body(page).contains(company));
        assertTrue(agencyRepository.findByCompanyName(company).orElseThrow().isAwaitingSignupApproval());

        send(post("/api/agency-signup-requests/approve").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", token), 200);

        Agency approved = agencyRepository.findByCompanyName(company).orElseThrow();
        assertEquals(AgencyStatus.VERIFY, approved.getStatus());
        assertFalse(approved.isAwaitingSignupApproval());
        MvcResult ok = send(login("altaweb@inmo.com"), 200);
        assertEquals("AGENCY", JsonPath.read(body(ok), "$.rol"));

        //El link sirve una sola vez
        send(post("/api/agency-signup-requests/approve").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", token), 404);
        send(get("/api/agency-signup-requests/review").param("token", token), 404);
    }

    @Test @Order(21)
    void rechazarUnAltaBorraLaInmobiliariaYSuUsuario() throws Exception {
        String company = "Rechazo Web " + suffix();
        send(post("/api/agency-signup-requests").contentType(MediaType.APPLICATION_JSON)
                .content(signupJson(company, "30-70000333-4", "rechazo@inmo.com", "2346477772", "Calle Rechazo 202")), 204);
        String token = reviewTokenFromMail(company);

        //Un token inventado no hace nada
        send(post("/api/agency-signup-requests/deny").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", "inventado"), 404);

        send(post("/api/agency-signup-requests/deny").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("token", token), 200);

        assertTrue(agencyRepository.findByCompanyName(company).isEmpty());
        assertFalse(userRepository.existsByEmail("rechazo@inmo.com"));
        send(login("rechazo@inmo.com"), 401);

        //Los datos quedan libres para darse de alta de nuevo
        send(post("/api/agency-signup-requests").contentType(MediaType.APPLICATION_JSON)
                .content(signupJson(company, "30-70000333-4", "rechazo@inmo.com", "2346477772", "Calle Rechazo 202")), 204);
    }

    private String signupJson(String company, String cuit, String email, String phone, String address) {
        return "{\"contactName\":\"Contacto Web\",\"companyName\":\"" + company + "\",\"publicName\":\"" + company
                + "\",\"cuit\":\"" + cuit + "\",\"email\":\"" + email + "\",\"password\":\"clave12345\","
                + "\"phoneNumber\":\"" + phone + "\",\"address\":\"" + address + "\"}";
    }

    private MockHttpServletRequestBuilder login(String email) {
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave12345\"}");
    }

    //Mailpit guarda los mails de corridas anteriores: el nombre lleva un sufijo al azar
    private String suffix() {
        return Integer.toString(new Random().nextInt(0x100000), 36).toUpperCase();
    }

    private String reviewTokenFromMail(String company) throws Exception {
        String query = java.net.URLEncoder.encode("to:zaguaninmobiliarias@gmail.com subject:\"" + company + "\"",
                StandardCharsets.UTF_8);
        String search = http.send(HttpRequest.newBuilder(URI.create("http://localhost:8025/api/v1/search?query=" + query))
                .GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
        List<String> ids = JsonPath.read(search, "$.messages[*].ID");
        assertEquals(1, ids.size(), () -> "Mails encontrados: " + search);

        String message = http.send(HttpRequest.newBuilder(URI.create("http://localhost:8025/api/v1/message/" + ids.get(0)))
                .GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
        String html = JsonPath.read(message, "$.HTML");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("/api/agency-signup-requests/review\\?token=([A-Za-z0-9_-]+)").matcher(html);
        assertTrue(m.find(), () -> "El mail no trae el link: " + html);
        return m.group(1);
    }

    // ---------------------------------------------------------------- helpers

    private String registerJson(String name, String email, String phone, String agencyCode) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"clave12345\","
                + "\"phoneNumber\":\"" + phone + "\",\"agencyCode\":\"" + agencyCode + "\"}";
    }

    private User saveUser(String name, String email, String phone, UserRol rol) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode("clave12345"));
        u.setPhoneNumber(phone);
        u.setAgencyId(agencyId);
        u.setActive(true);
        u.setRol(rol);
        return userRepository.save(u);
    }

    private Cookie cookieOf(User u) {
        return new Cookie("token", jwtService.generateToken(u, false));
    }

    private Long createProperty(String address, String type, String city, int rooms) throws Exception {
        String json = "{\"address\":\"" + address + "\",\"type\":\"" + type + "\",\"province\":\"Buenos Aires\","
                + "\"city\":\"" + city + "\",\"agencyId\":" + agencyId + ",\"rooms\":" + rooms + ",\"size\":120,"
                + "\"condition\":\"GOOD\",\"occupancy\":\"VACANT\"}";
        return id(send(post("/api/properties").cookie(ownerCookie).contentType(MediaType.APPLICATION_JSON).content(json), 201));
    }

    private String personJson(String name, String dni, String email) {
        return "{\"agencyId\":" + agencyId + ",\"name\":\"" + name + "\",\"email\":\"" + email
                + "\",\"phone\":\"2346455555\",\"dni\":\"" + dni + "\"}";
    }

    private String leadJson(Long propertyId, Long people, Long userId, String stage) {
        return "{\"propertyId\":" + propertyId + ",\"peopleId\":" + people + ",\"userId\":" + userId + ",\"stage\":\"" + stage + "\"}";
    }

    private long countPeople() throws Exception {
        Integer total = JsonPath.read(body(send(get("/api/people").cookie(ownerCookie), 200)), "$.totalElements");
        return total;
    }

    private MvcResult send(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        MvcResult r = mvc.perform(request).andReturn();
        assertEquals(expectedStatus, r.getResponse().getStatus(),
                () -> "Respuesta: " + safeBody(r));
        return r;
    }

    private String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String safeBody(MvcResult r) {
        try {
            return body(r);
        } catch (Exception e) {
            return "?";
        }
    }

    private Long id(MvcResult r) throws Exception {
        return ((Number) JsonPath.read(body(r), "$.id")).longValue();
    }

    private void record(String cp, String result) {
        resultados.put(cp, result);
    }

    private record FilePart(String name, String contentType, byte[] content) {
    }

    private FilePart jpg(String name, int size) {
        byte[] bytes = new byte[size];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        return new FilePart(name, "image/jpeg", bytes);
    }

    //Las fotos van por HTTP real y no por MockMvc: el limite de 5 MB lo aplica el servidor
    //(spring.servlet.multipart) al leer el pedido, y MockMvc no pasa por ahi
    private HttpResponse<String> uploadPhotos(Long propertyId, List<FilePart> files) throws Exception {
        String boundary = "----zaguan" + UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (FilePart f : files) {
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"files\"; filename=\"" + f.name()
                    + "\"\r\nContent-Type: " + f.contentType() + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(f.content());
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/properties/" + propertyId + "/photos"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("Cookie", "token=" + ownerCookie.getValue())
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> getHttp(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Cookie", "token=" + token)
                .GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}

package com.manuel.zaguan_inmobiliarias.controller.agency;

import com.manuel.zaguan_inmobiliarias.entity.agency.Agency;
import com.manuel.zaguan_inmobiliarias.entity.user.User;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencySignupReviewService;
import com.manuel.zaguan_inmobiliarias.service.agency.AgencySignupReviewService.PendingSignup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.util.Optional;

//Las paginas a las que lleva el link del mail que le llega a Zaguan cuando una inmobiliaria se da
//de alta. Devuelven HTML y no JSON: se abren directo en el navegador, sin el front y sin login (el
//token del link es la credencial).
//El GET solo muestra los datos y los botones; aprobar y rechazar son POST. Asi un antivirus o la
//vista previa del correo, que abren los links por su cuenta, no deciden nada
@Tag(name = "Alta de agencias", description = "Solicitudes de alta desde la web y su verificación por mail")
@SecurityRequirements() //Publico: sin candado en Swagger
@RestController
@RequestMapping(value = "/api/agency-signup-requests", produces = MediaType.TEXT_HTML_VALUE)
@AllArgsConstructor
public class AgencySignupReviewController {

    private static final String INVALID_LINK =
            "El link no es válido o ya se usó: la inmobiliaria ya fue aprobada o rechazada.";

    private final AgencySignupReviewService agencySignupReviewService;

    @Operation(summary = "Página para revisar una solicitud de alta")
    @GetMapping("/review")
    public ResponseEntity<String> review(@RequestParam(required = false) String token) {
        Optional<PendingSignup> pending = agencySignupReviewService.findPending(token);
        if (pending.isEmpty()) {
            return page(HttpStatus.NOT_FOUND, "Link inválido", "<p>" + INVALID_LINK + "</p>");
        }

        Agency agency = pending.get().agency();
        User owner = pending.get().owner();
        String t = esc(token.trim());
        String body = """
                <p>Esta inmobiliaria se dio de alta y espera la verificación. Hasta que la apruebes no puede entrar.</p>
                <table>
                  %s%s%s%s%s%s%s%s
                </table>
                <div class="actions">
                  <form method="post" action="approve"><input type="hidden" name="token" value="%s">
                    <button class="approve" type="submit">Aprobar</button></form>
                  <form method="post" action="deny" onsubmit="return confirm('¿Rechazar y borrar esta solicitud?')">
                    <input type="hidden" name="token" value="%s">
                    <button class="deny" type="submit">Rechazar</button></form>
                </div>
                <p class="note">Rechazar borra la inmobiliaria y su usuario, y le avisa por mail.</p>
                """.formatted(
                row("Razón social", agency.getCompanyName()),
                row("Nombre público", agency.getPublicName()),
                row("CUIT", agency.getCuit()),
                row("Email", agency.getEmail()),
                row("Teléfono", agency.getPhoneNumber()),
                row("Dirección", agency.getAddress()),
                row("Web", agency.getWebURL() == null ? "-" : agency.getWebURL()),
                row("Contacto", owner == null ? "-" : owner.getName()),
                t, t);
        return page(HttpStatus.OK, "Verificar " + agency.getCompanyName(), body);
    }

    @Operation(summary = "Aprobar una solicitud de alta")
    @PostMapping(value = "/approve", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> approve(@RequestParam(required = false) String token) {
        return agencySignupReviewService.approve(token)
                .map(agency -> page(HttpStatus.OK, "Inmobiliaria aprobada",
                        "<p><strong>" + esc(agency.getCompanyName()) + "</strong> quedó verificada. "
                                + "Ya puede entrar y le avisamos a " + esc(agency.getEmail()) + ".</p>"))
                .orElseGet(() -> page(HttpStatus.NOT_FOUND, "Link inválido", "<p>" + INVALID_LINK + "</p>"));
    }

    @Operation(summary = "Rechazar una solicitud de alta")
    @PostMapping(value = "/deny", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> deny(@RequestParam(required = false) String token) {
        return agencySignupReviewService.deny(token)
                .map(agency -> page(HttpStatus.OK, "Solicitud rechazada",
                        "<p>Se rechazó y borró la solicitud de <strong>" + esc(agency.getCompanyName())
                                + "</strong>. Le avisamos a " + esc(agency.getEmail()) + ".</p>"))
                .orElseGet(() -> page(HttpStatus.NOT_FOUND, "Link inválido", "<p>" + INVALID_LINK + "</p>"));
    }

    private static String row(String label, String value) {
        return "<tr><th>" + label + "</th><td>" + esc(value) + "</td></tr>";
    }

    private static String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }

    //Los datos los escribio alguien sin cuenta: todo pasa por esc. no-store y noindex porque la
    //pagina lleva el token
    private static ResponseEntity<String> page(HttpStatus status, String title, String body) {
        String html = """
                <!doctype html>
                <html lang="es"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="robots" content="noindex">
                <title>%s · Zaguan</title>
                <style>
                  body{font-family:system-ui,sans-serif;max-width:560px;margin:40px auto;padding:0 16px;color:#222}
                  h1{font-size:1.4rem} table{border-collapse:collapse;width:100%%;margin:16px 0}
                  th,td{text-align:left;padding:6px 8px;border-bottom:1px solid #ddd} th{width:40%%;color:#555}
                  .actions{display:flex;gap:12px} button{font-size:1rem;padding:10px 20px;border:0;border-radius:6px;cursor:pointer;color:#fff}
                  .approve{background:#1a7f37} .deny{background:#b42318} .note{color:#666;font-size:.9rem}
                </style></head>
                <body><h1>%s</h1>%s</body></html>
                """.formatted(esc(title), esc(title), body);
        return ResponseEntity.status(status)
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .body(html);
    }
}

package tn.esprit.evolutionlab.m5.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.Map;

/**
 * Transforme toutes les erreurs de M5 en "Problem Details" (standard RFC 9457, application/problem+json) :
 * type, title, status, detail, instance. On ajoute error, message, fields et timestamp, lus par le frontend.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static ProblemDetail problem(HttpStatusCode status, String code, String message, Map<String, String> fields) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, message);
        p.setProperty("error", code);
        p.setProperty("message", message);
        if (fields != null && !fields.isEmpty()) p.setProperty("fields", fields);
        p.setProperty("timestamp", Instant.now().toString());
        return p;
    }

    /** Erreurs métier de M5 : 400, 404, 409, 503. */
    @ExceptionHandler(ApiException.class)
    public ProblemDetail api(ApiException e) {
        return problem(e.status(), e.code(), e.getMessage(), e.fields());
    }

    /** 401 : pas de jeton, ou jeton invalide (voir SecurityConfig). */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> unauthenticated(AuthenticationException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Vous devez vous connecter.", null));
    }

    /** 403 : jeton valide, mais rôle insuffisant. */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail denied(AccessDeniedException e) {
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Vous n'avez pas le droit d'effectuer cette action.", null);
    }

    /** 500 : erreur imprévue. Le détail technique va dans les logs, jamais dans la réponse. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail other(Exception e) {
        log.error("Erreur inattendue", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Une erreur est survenue.", null);
    }

    /** Erreurs reconnues par Spring : JSON illisible ou paramètre manquant (400), adresse inconnue (404), méthode refusée (405)... */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) log.error("Erreur inattendue", e);
        ProblemDetail p = switch (status.value()) {
            case 400 -> problem(status, "VALIDATION_ERROR", "Requête invalide.", null);
            case 404 -> problem(status, "NOT_FOUND", "Cette adresse n'existe pas.", null);
            case 405 -> problem(status, "METHOD_NOT_ALLOWED", "Cette méthode n'est pas acceptée ici.", null);
            case 415 -> problem(status, "UNSUPPORTED_MEDIA_TYPE", "Envoyez du JSON.", null);
            default -> problem(status, "ERROR", "La demande n'a pas pu être traitée.", null);
        };
        return super.handleExceptionInternal(e, p, headers, status, request);
    }
}

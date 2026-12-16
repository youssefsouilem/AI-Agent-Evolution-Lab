package com.aiagentlab.benchmark.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Toutes les erreurs suivent la norme RFC 7807 (Problem Details, application/problem+json) :
 * { "title", "status", "detail" } + les champs "error" (code lisible par le frontend) et "message" (texte)
 * gardés pour ne rien casser côté frontend.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ProblemDetail api(ApiException e) {
        return problem(e.status(), titre(e.status()), e.code(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalid(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .reduce((a, b) -> a + " ; " + b).orElse("Requête invalide");
        return problem(HttpStatus.BAD_REQUEST, "Validation échouée", "VALIDATION_ERROR", detail);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ProblemDetail unreadable(Exception e) {
        return problem(HttpStatus.BAD_REQUEST, "Requête incorrecte", "BAD_REQUEST",
                "Requête illisible ou paramètre manquant");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String code, String message) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, message);
        pd.setTitle(title);
        pd.setProperty("error", code);
        pd.setProperty("message", message);
        return pd;
    }

    private static String titre(HttpStatus s) {
        return switch (s) {
            case NOT_FOUND -> "Ressource introuvable";
            case CONFLICT -> "Conflit";
            case BAD_REQUEST -> "Requête incorrecte";
            case FORBIDDEN -> "Accès refusé";
            default -> s.getReasonPhrase();
        };
    }
}

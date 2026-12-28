package tn.esprit.apigateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ConnectException;
import java.time.Instant;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GatewayErrorWebExceptionHandler implements WebExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GatewayErrorWebExceptionHandler.class);
    private final ObjectMapper objectMapper;

    public GatewayErrorWebExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(exception);
        }
        HttpStatus status = statusFor(exception);
        String errorCode = switch (status) {
            case BAD_GATEWAY -> "BAD_GATEWAY";
            case GATEWAY_TIMEOUT -> "GATEWAY_TIMEOUT";
            default -> "SERVICE_UNAVAILABLE";
        };
        String message = switch (status) {
            case BAD_GATEWAY -> "Réponse invalide du service distant.";
            case GATEWAY_TIMEOUT -> "Le service distant n'a pas répondu à temps.";
            default -> "Service temporairement indisponible.";
        };
        LOGGER.warn("Gateway request failed with status {} for path {}", status.value(),
                exchange.getRequest().getURI().getPath());
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(new SecurityConfig.GatewayError(
                    Instant.now(), status.value(), status.getReasonPhrase(), errorCode, message,
                    exchange.getRequest().getURI().getPath()));
        } catch (IOException serializationFailure) {
            return Mono.error(serializationFailure);
        }
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private HttpStatus statusFor(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof TimeoutException
                    || cause.getClass().getName().contains("ReadTimeoutException")) {
                return HttpStatus.GATEWAY_TIMEOUT;
            }
            if (cause instanceof ResponseStatusException statusException
                    && statusException.getStatusCode().is5xxServerError()) {
                return HttpStatus.valueOf(statusException.getStatusCode().value());
            }
            if (cause instanceof ConnectException
                    || cause.getClass().getName().contains("ConnectTimeoutException")) {
                return HttpStatus.SERVICE_UNAVAILABLE;
            }
        }
        return HttpStatus.BAD_GATEWAY;
    }
}

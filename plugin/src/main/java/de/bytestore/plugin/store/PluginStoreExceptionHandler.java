package de.bytestore.plugin.store;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@ConditionalOnProperty(prefix = "jmix.store", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PluginStoreExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<PluginStoreErrorResponse> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new PluginStoreErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<PluginStoreErrorResponse> forbidden(SecurityException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new PluginStoreErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<PluginStoreErrorResponse> conflict(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new PluginStoreErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<PluginStoreErrorResponse> integrityConflict(DataIntegrityViolationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new PluginStoreErrorResponse("The requested store change conflicts with existing data"));
    }
}
package io.github.thekshy.acs.exception;

import io.github.thekshy.acs.model.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 统一异常映射：controller 只写 happy path，异常在这里统一翻译成 {@link ApiError}。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AgentNotFoundException.class)
    public ResponseEntity<ApiError> agentNotFound(AgentNotFoundException ex, HttpServletRequest req) {
        return ResponseEntity.status(404).body(
                ApiError.of(404, "Agent not found", ex.getMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(ToolNotFoundException.class)
    public ResponseEntity<ApiError> toolNotFound(ToolNotFoundException ex, HttpServletRequest req) {
        return ResponseEntity.status(404).body(
                ApiError.of(404, "Tool not found", ex.getMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(PermissionDeniedException.class)
    public ResponseEntity<ApiError> permissionDenied(PermissionDeniedException ex, HttpServletRequest req) {
        log.warn("Permission denied at {}: {}", req.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(403).body(
                ApiError.of(403, "Permission denied", ex.getMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> badRequest(IllegalArgumentException ex, HttpServletRequest req) {
        return ResponseEntity.status(400).body(
                ApiError.of(400, "Bad request", ex.getMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> fallback(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception at {}", req.getRequestURI(), ex);
        return ResponseEntity.status(500).body(
                ApiError.of(500, "Internal error", ex.getMessage(), req.getRequestURI()));
    }
}

package com.aplication.rest.SpringBootRest.advice;

import com.aplication.rest.SpringBootRest.wrapper.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            org.springframework.web.context.request.WebRequest request) {

        List<String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .toList();

        ApiResponse<Object> errorResponse = new ApiResponse<>(
                "error",
                null,
                Map.of("errors", errors, "timestamp", LocalDateTime.now())
        );

        return ResponseEntity.status(statusCode.value()).body(errorResponse);
    }

    // Without these two handlers, the catch-all below turned failed logins and
    // missing permissions into HTTP 500 instead of 401 / 403.
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleAuthentication(AuthenticationException ex, HttpServletRequest req) {
        return error(HttpStatus.UNAUTHORIZED, "Invalid credentials", req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return error(HttpStatus.FORBIDDEN, "Access denied", req);
    }

    private ResponseEntity<ApiResponse<Object>> error(HttpStatus status, String message, HttpServletRequest req) {
        ApiResponse<Object> body = new ApiResponse<>("error", null, Map.of("message", message, "path", req.getRequestURI()));
        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleGeneric(Exception ex, HttpServletRequest req) {
        ApiResponse<Object> errorResponse = new ApiResponse<>(
                "error",
                null,
                Map.of("message", ex.getMessage(), "path", req.getRequestURI())
        );
        return ResponseEntity.status(500).body(errorResponse);
    }
}
package app.controller;

import app.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.logging.Level;
import java.util.logging.Logger;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOG = Logger.getLogger(GlobalExceptionHandler.class.getName());
    public record ErrorBody(String error, String message) {}

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorBody> validation(ValidationException e) {
        return error(400, "validation_error", e.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorBody> notFound(NotFoundException e) {
        return error(404, "not_found", e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorBody> conflict(ConflictException e) {
        return error(409, "conflict", e.getMessage());
    }

    @ExceptionHandler(RuleViolationException.class)
    public ResponseEntity<ErrorBody> rule(RuleViolationException e) {
        return error(422, "rule_violation", e.getMessage());
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorBody> api(ApiException e) {
        return error(e.status(), e.code(), e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> invalidBody(HttpMessageNotReadableException e) {
        return error(400, "bad_request", "Ожидается корректный JSON-объект");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorBody> method(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(405).headers(e.getHeaders())
                .body(new ErrorBody("method_not_allowed", "Метод не поддерживается"));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Void> notAcceptable() {
        return ResponseEntity.status(406).build();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> other(Exception e) {
        if (e instanceof ErrorResponse response) {
            int status = response.getStatusCode().value();
            if (status == 404) {
                return error(404, "not_found", "Такого адреса нет");
            }
            if (status < 500) {
                return ResponseEntity.status(status).headers(response.getHeaders())
                        .body(new ErrorBody("bad_request", "Некорректный запрос"));
            }
        }
        LOG.log(Level.SEVERE, "Внутренняя ошибка сервера", e);
        return error(500, "internal_error", "Внутренняя ошибка сервера");
    }

    private ResponseEntity<ErrorBody> error(int status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorBody(code, message));
    }
}

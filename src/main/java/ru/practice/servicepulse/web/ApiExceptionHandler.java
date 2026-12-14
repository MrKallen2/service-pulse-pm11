package ru.practice.servicepulse.web;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ru.practice.servicepulse.domain.NoObservationsException;

import java.util.stream.Collectors;

/**
 * Централизованная обработка ошибок: исключения предметной области
 * преобразуются в ответ формата Problem Details (тип, статус, заголовок,
 * описание), непредвиденные исключения — в ответ с кодом 500 без
 * раскрытия внутренних сведений.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /** Период без единого наблюдения — система не выдумывает состояние. */
    @ExceptionHandler(NoObservationsException.class)
    public ResponseEntity<ProblemDetail> noObservations(NoObservationsException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY,
                "No monitoring observations at the start of the requested period");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> statusException(ResponseStatusException e) {
        HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
        String detail = e.getReason() != null ? e.getReason()
                : (status != null ? status.getReasonPhrase() : "Request failed");
        return problem(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR, detail);
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ProblemDetail> duplicate(DuplicateKeyException e) {
        return problem(HttpStatus.CONFLICT,
                "Application with this name or health URL already exists");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return problem(HttpStatus.BAD_REQUEST, detail);
    }

    @ExceptionHandler({MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> badRequest(Exception e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid or missing request parameter");
    }

    /** Маршрут, не описанный программным интерфейсом. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> routeNotFound(NoResourceFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Route not found");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> unexpected(Exception e) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal server error");
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(java.net.URI.create(
                "https://service-pulse.local/problems/" + status.value()));
        return ResponseEntity.status(status).body(problem);
    }
}

package bg.tues.vulntrack.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns every error into a response of one format, {@link ProblemDetail} (RFC 9457). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** The invalid fields and what is wrong with each of them are in the property "errors". */
    @ExceptionHandler
    public ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ObjectError error : e.getBindingResult().getAllErrors()) {
            String name = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
            // Spring's own message for a value of the wrong type names Java classes.
            boolean wrongType = error instanceof FieldError fieldError && fieldError.isBindingFailure();
            errors.putIfAbsent(name, wrongType ? "Невалидна стойност." : error.getDefaultMessage());
        }
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Има невалидни данни.");
        problem.setProperty("errors", errors);
        return problem;
    }

    /** Broken JSON, or a value of the wrong type in the JSON or in the address. */
    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class})
    public ProblemDetail handleUnreadable() {
        return problem(HttpStatus.BAD_REQUEST, "Заявката не може да бъде прочетена.");
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidInput(InvalidInputException e) {
        return problem(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    public ProblemDetail handleForbidden(ForbiddenException e) {
        return problem(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler
    public ProblemDetail handleNotFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Also handles the subclass {@link InvalidTransitionException}. */
    @ExceptionHandler
    public ProblemDetail handleConflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, e.getMessage());
    }

    /** Somebody else changed the same row, or the database stopped one of two requests waiting for each other. */
    @ExceptionHandler({OptimisticLockingFailureException.class, PessimisticLockingFailureException.class})
    public ProblemDetail handleOptimisticLock() {
        return problem(HttpStatus.CONFLICT, "Записът беше променен от друг. Презаредете и опитайте отново.");
    }

    /** The database message names tables and columns, so it goes only to the log. */
    @ExceptionHandler
    public ProblemDetail handleIntegrity(DataIntegrityViolationException e) {
        LOG.warn("Rejected by the database: {}", e.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, "Операцията противоречи на вече записани данни.");
    }

    /** Spring's own web errors (unknown address, wrong method) keep their status; anything else is a bug. */
    @ExceptionHandler
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
        if (e instanceof ErrorResponse response) {
            HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
            return ResponseEntity.status(status)
                    .headers(response.getHeaders())
                    .body(problem(status, webErrorDetail(status)));
        }
        LOG.error("Unexpected error", e);
        return ResponseEntity.internalServerError()
                .body(problem(HttpStatus.INTERNAL_SERVER_ERROR, "Възникна неочаквана грешка."));
    }

    private static String webErrorDetail(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "Няма такъв адрес.";
            case METHOD_NOT_ALLOWED -> "Адресът не поддържа този метод.";
            case NOT_ACCEPTABLE, UNSUPPORTED_MEDIA_TYPE -> "Форматът на данните не се поддържа.";
            default -> "Заявката не може да бъде изпълнена.";
        };
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}

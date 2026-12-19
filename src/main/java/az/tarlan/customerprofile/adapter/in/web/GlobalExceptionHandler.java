package az.tarlan.customerprofile.adapter.in.web;

import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  @ExceptionHandler(EmailAlreadyExistsException.class)
  ResponseEntity<ProblemDetail> handleEmailExists(EmailAlreadyExistsException e) {
    return problem(HttpStatus.CONFLICT, "Email already exists", e.getMessage());
  }

  @ExceptionHandler(PinAlreadyExistsException.class)
  ResponseEntity<ProblemDetail> handlePinExists(PinAlreadyExistsException e) {
    return problem(HttpStatus.CONFLICT, "PIN already exists", e.getMessage());
  }

  @ExceptionHandler(IllegalArgumentException.class)
  ResponseEntity<ProblemDetail> handleIllegalArgument(IllegalArgumentException e) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid request", e.getMessage());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
    log.error("Unhandled exception", e);
    return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", "Unexpected error");
  }

  @Override
  protected Mono<ResponseEntity<Object>> handleWebExchangeBindException(
      WebExchangeBindException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      ServerWebExchange exchange) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, "Request validation failed");
    detail.setTitle("Invalid request");
    List<FieldViolation> errors =
        ex.getFieldErrors().stream()
            .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
            .toList();
    detail.setProperty("errors", errors);
    return Mono.just(ResponseEntity.status(status).headers(headers).body(detail));
  }

  private static ResponseEntity<ProblemDetail> problem(
      HttpStatus status, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    return ResponseEntity.status(status).body(problem);
  }

  record FieldViolation(String field, String message) {}
}

package az.tarlan.customerprofile.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import az.tarlan.customerprofile.application.port.in.CreateCustomerCommand;
import az.tarlan.customerprofile.application.port.in.CreateCustomerUseCase;
import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(CustomerController.class)
@Import(GlobalExceptionHandler.class)
class CustomerControllerTest {

  private static final String URI = "/api/v1/customers";

  @Autowired private WebTestClient client;
  @MockitoBean private CreateCustomerUseCase createCustomerUseCase;

  private WebTestClient.ResponseSpec post(String body) {
    return client
        .post()
        .uri(URI)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(body)
        .exchange();
  }

  private static String json(String email, String firstName, String lastName, String pin) {
    return """
    {"email": %s, "firstName": %s, "lastName": %s, "pin": %s}
    """
        .formatted(quote(email), quote(firstName), quote(lastName), quote(pin));
  }

  private static String quote(String value) {
    return value == null ? "null" : "\"" + value + "\"";
  }

  private static Customer customer(Pin pin) {
    return new Customer(
        UUID.fromString("11111111-1111-1111-1111-111111111111"),
        pin,
        "John",
        "Doe",
        new Email("john@example.com"));
  }

  @Test
  void createsCustomerAndHidesPin() {
    when(createCustomerUseCase.createCustomer(any()))
        .thenReturn(Mono.just(customer(new Pin("AB12CD3"))));

    post(json("john@example.com", "John", "Doe", "AB12CD3"))
        .expectStatus()
        .isCreated()
        .expectBody()
        .jsonPath("$.customerId")
        .isEqualTo("11111111-1111-1111-1111-111111111111")
        .jsonPath("$.email")
        .isEqualTo("john@example.com")
        .jsonPath("$.status")
        .isEqualTo("ACTIVE")
        .jsonPath("$.hasPin")
        .isEqualTo(true)
        .jsonPath("$.pin")
        .doesNotExist();

    ArgumentCaptor<CreateCustomerCommand> captor =
        ArgumentCaptor.forClass(CreateCustomerCommand.class);
    verify(createCustomerUseCase).createCustomer(captor.capture());
    org.assertj.core.api.Assertions.assertThat(captor.getValue())
        .isEqualTo(new CreateCustomerCommand("john@example.com", "John", "Doe", "AB12CD3"));
  }

  @Test
  void createsCustomerWithoutPin() {
    when(createCustomerUseCase.createCustomer(any())).thenReturn(Mono.just(customer(null)));

    post(json("john@example.com", "John", "Doe", null))
        .expectStatus()
        .isCreated()
        .expectBody()
        .jsonPath("$.hasPin")
        .isEqualTo(false);
  }

  @Test
  void rejectsInvalidFieldsWithFieldErrorsAndNoEchoedValues() {
    post(json("not-an-email", " ", "Doe", "abc"))
        .expectStatus()
        .isBadRequest()
        .expectHeader()
        .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("Invalid request")
        .jsonPath("$.errors[?(@.field=='email')]")
        .exists()
        .jsonPath("$.errors[?(@.field=='firstName')]")
        .exists()
        .jsonPath("$.errors[?(@.field=='pin')]")
        .exists()
        .jsonPath("$.errors[?(@.field=='lastName')]")
        .doesNotExist()
        .consumeWith(result -> {
          String body = new String(result.getResponseBody());
          org.assertj.core.api.Assertions.assertThat(body)
              .doesNotContain("not-an-email")
              .doesNotContain("abc");
        });

    verify(createCustomerUseCase, never()).createCustomer(any());
  }

  @Test
  void rejectsMissingBody() {
    client
        .post()
        .uri(URI)
        .contentType(MediaType.APPLICATION_JSON)
        .exchange()
        .expectStatus()
        .isBadRequest();
  }

  @Test
  void rejectsMalformedJson() {
    post("{not json").expectStatus().isBadRequest();
  }

  @Test
  void rejectsUnsupportedContentType() {
    client
        .post()
        .uri(URI)
        .contentType(MediaType.TEXT_PLAIN)
        .bodyValue("hello")
        .exchange()
        .expectStatus()
        .isEqualTo(415);
  }

  @Test
  void returnsConflictWhenEmailExists() {
    when(createCustomerUseCase.createCustomer(any()))
        .thenReturn(Mono.error(new EmailAlreadyExistsException()));

    post(json("john@example.com", "John", "Doe", null))
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("Email already exists")
        .jsonPath("$.status")
        .isEqualTo(409);
  }

  @Test
  void returnsConflictWhenPinExists() {
    when(createCustomerUseCase.createCustomer(any()))
        .thenReturn(Mono.error(new PinAlreadyExistsException()));

    post(json("john@example.com", "John", "Doe", "AB12CD3"))
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("PIN already exists");
  }

  @Test
  void mapsDomainValidationFailureToBadRequest() {
    when(createCustomerUseCase.createCustomer(any()))
        .thenThrow(new IllegalArgumentException("Invalid email format"));

    post(json("john@example.com", "John", "Doe", null)).expectStatus().isBadRequest();
  }

  @Test
  void hidesDetailsOfUnexpectedErrors() {
    when(createCustomerUseCase.createCustomer(any()))
        .thenReturn(Mono.error(new IllegalStateException("db password is secret")));

    post(json("john@example.com", "John", "Doe", null))
        .expectStatus()
        .is5xxServerError()
        .expectBody()
        .jsonPath("$.detail")
        .isEqualTo("Unexpected error")
        .consumeWith(result ->
            org.assertj.core.api.Assertions.assertThat(new String(result.getResponseBody()))
                .doesNotContain("secret"));
  }
}

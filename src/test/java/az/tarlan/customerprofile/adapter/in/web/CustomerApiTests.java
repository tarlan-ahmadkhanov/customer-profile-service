package az.tarlan.customerprofile.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import az.tarlan.customerprofile.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/** End-to-end: HTTP → controller → service → R2DBC → PostgreSQL (Testcontainers). Needs Docker. */
@AutoConfigureWebTestClient
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class CustomerApiTests {

  private static final String URI = "/api/v1/customers";

  @Autowired private WebTestClient client;

  private static String uniqueEmail() {
    return UUID.randomUUID() + "@example.com";
  }

  private static String uniquePin() {
    return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
  }

  private WebTestClient.ResponseSpec create(String email, String pin) {
    String body =
        """
        {"email": "%s", "firstName": "John", "lastName": "Doe", "pin": %s}
        """
            .formatted(email, pin == null ? "null" : "\"" + pin + "\"");
    return client
        .post()
        .uri(URI)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(body)
        .exchange();
  }

  @Test
  void createsCustomerThenRejectsDuplicateEmail() {
    String email = uniqueEmail();

    create(email, null)
        .expectStatus()
        .isCreated()
        .expectBody()
        .jsonPath("$.hasPin")
        .isEqualTo(false);

    create(email, null).expectStatus().isEqualTo(409);
  }

  @Test
  void emailIsCaseInsensitive() {
    String email = uniqueEmail();

    create(email, null).expectStatus().isCreated();

    create(email.toUpperCase(), null).expectStatus().isEqualTo(409);
  }

  @Test
  void rejectsDuplicatePin() {
    String pin = uniquePin();

    create(uniqueEmail(), pin).expectStatus().isCreated();

    create(uniqueEmail(), pin)
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("PIN already exists");
  }

  @Test
  void allowsManyCustomersWithoutPin() {
    create(uniqueEmail(), null).expectStatus().isCreated();
    create(uniqueEmail(), null).expectStatus().isCreated();
  }

  @Test
  void exposesHttpServerMetrics() {
    create(uniqueEmail(), null).expectStatus().isCreated();

    String metrics =
        client
            .get()
            .uri("/actuator/prometheus")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

    assertThat(metrics).contains("http_server_requests_seconds_count");
    assertThat(metrics).contains("uri=\"/api/v1/customers\"");
  }

  @Test
  void accessLogHasTraceIdAndNoPersonalData(CapturedOutput output) {
    String email = uniqueEmail();
    String pin = uniquePin();

    create(email, pin).expectStatus().isCreated();

    assertThat(output.getAll())
        .contains("POST /api/v1/customers -> 201")
        .containsPattern("\\[[0-9a-f]{32}-[0-9a-f]{16}\\] .*AccessLogFilter")
        .doesNotContain(email)
        .doesNotContain(pin);
  }

  @Test
  void servesOpenApiContract() {
    String body =
        client
            .get()
            .uri("/openapi/customer-profile-api.yaml")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

    assertThat(body).contains("openapi: 3.0.3").contains("/api/v1/customers");
  }

  @Test
  void swaggerUiIsServedAndPointsAtTheContract() {
    client.get().uri("/swagger-ui/index.html").exchange().expectStatus().isOk();

    client
        .get()
        .uri("/v3/api-docs/swagger-config")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.url")
        .isEqualTo("/openapi/customer-profile-api.yaml");
  }
}

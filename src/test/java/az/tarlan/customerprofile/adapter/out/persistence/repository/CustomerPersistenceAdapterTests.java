package az.tarlan.customerprofile.adapter.out.persistence.repository;

import static org.assertj.core.api.Assertions.assertThat;

import az.tarlan.customerprofile.TestcontainersConfiguration;
import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.CustomerStatus;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.test.StepVerifier;

/** Runs against a real PostgreSQL (Testcontainers) with Flyway migrations applied. Needs Docker. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CustomerPersistenceAdapterTests {

  @Autowired private CustomerPersistenceAdapter adapter;

  private static String uniqueEmail() {
    return UUID.randomUUID() + "@example.com";
  }

  private static Customer customer(String email, Pin pin) {
    return new Customer(UUID.randomUUID(), pin, "John", "Doe", new Email(email));
  }

  @Test
  void savesAndFindsCustomerWithPin() {
    String pin = "P" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
    Customer withPin = customer(uniqueEmail(), new Pin(pin));

    StepVerifier.create(adapter.save(withPin).then(adapter.findByPin(new Pin(pin))))
        .assertNext(found -> assertThat(found.getCustomerId()).isEqualTo(withPin.getCustomerId()))
        .verifyComplete();
  }

  @Test
  void findsCustomerByEmailAndId() {
    Customer customer = customer(uniqueEmail(), null);

    StepVerifier.create(adapter.save(customer).then(adapter.findByEmail(customer.getEmail())))
        .assertNext(found -> {
          assertThat(found.getCustomerId()).isEqualTo(customer.getCustomerId());
          assertThat(found.getPin()).isEmpty();
          assertThat(found.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        })
        .verifyComplete();

    StepVerifier.create(adapter.findById(customer.getCustomerId()))
        .assertNext(found -> assertThat(found.getEmail()).isEqualTo(customer.getEmail()))
        .verifyComplete();
  }

  @Test
  void allowsManyCustomersWithoutPin() {
    StepVerifier.create(
            adapter
                .save(customer(uniqueEmail(), null))
                .then(adapter.save(customer(uniqueEmail(), null))))
        .expectNextCount(1)
        .verifyComplete();
  }

  @Test
  void rejectsDuplicateEmail() {
    String email = uniqueEmail();

    StepVerifier.create(
            adapter.save(customer(email, null)).then(adapter.save(customer(email, null))))
        .expectError(EmailAlreadyExistsException.class)
        .verify();
  }

  @Test
  void rejectsDuplicatePin() {
    String pin = "Q" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();

    StepVerifier.create(
            adapter
                .save(customer(uniqueEmail(), new Pin(pin)))
                .then(adapter.save(customer(uniqueEmail(), new Pin(pin)))))
        .expectError(PinAlreadyExistsException.class)
        .verify();
  }

  @Test
  void upsertPersistsStatusEmailAndPinChanges() {
    Customer customer = customer(uniqueEmail(), null);
    Email newEmail = new Email(uniqueEmail());
    Pin newPin =
        new Pin("R" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase());

    StepVerifier.create(
            adapter
                .save(customer)
                .doOnNext(c -> {
                  c.deactivate();
                  c.changeEmail(newEmail);
                  c.assignPin(newPin);
                })
                .flatMap(adapter::save)
                .then(adapter.findById(customer.getCustomerId())))
        .assertNext(found -> {
          assertThat(found.getStatus()).isEqualTo(CustomerStatus.INACTIVE);
          assertThat(found.getEmail()).isEqualTo(newEmail);
          assertThat(found.getPin()).contains(newPin);
        })
        .verifyComplete();
  }
}

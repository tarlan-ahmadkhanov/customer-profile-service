package az.tarlan.customerprofile.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerTest {

  private static final Pin PIN = new Pin("AB12CD3");
  private static final Email EMAIL = new Email("john@example.com");

  private Customer newCustomer() {
    return new Customer(UUID.randomUUID(), PIN, "John", "Doe", EMAIL);
  }

  @Test
  void newCustomerIsActiveAndKeepsAllFields() {
    UUID id = UUID.randomUUID();
    LocalDateTime before = LocalDateTime.now();

    Customer customer = new Customer(id, PIN, "John", "Doe", EMAIL);

    assertThat(customer.getCustomerId()).isEqualTo(id);
    assertThat(customer.getPin()).contains(PIN);
    assertThat(customer.getFirstName()).isEqualTo("John");
    assertThat(customer.getLastName()).isEqualTo("Doe");
    assertThat(customer.getEmail()).isEqualTo(EMAIL);
    assertThat(customer.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
    assertThat(customer.getCreatedAt()).isBetween(before, LocalDateTime.now());
  }

  @Test
  void deactivateSetsStatusToInactive() {
    Customer customer = newCustomer();

    customer.deactivate();

    assertThat(customer.getStatus()).isEqualTo(CustomerStatus.INACTIVE);
  }

  @Test
  void changeEmailReplacesEmail() {
    Customer customer = newCustomer();
    Email newEmail = new Email("new@example.com");

    customer.changeEmail(newEmail);

    assertThat(customer.getEmail()).isEqualTo(newEmail);
  }

  @Test
  void restoreKeepsStoredStatusAndCreationTime() {
    UUID id = UUID.randomUUID();
    LocalDateTime createdAt = LocalDateTime.of(2020, 1, 2, 3, 4, 5);

    Customer customer =
        Customer.restore(id, PIN, "John", "Doe", EMAIL, CustomerStatus.INACTIVE, createdAt);

    assertThat(customer.getCustomerId()).isEqualTo(id);
    assertThat(customer.getPin()).contains(PIN);
    assertThat(customer.getStatus()).isEqualTo(CustomerStatus.INACTIVE);
    assertThat(customer.getCreatedAt()).isEqualTo(createdAt);
  }

  @Test
  void pinIsOptional() {
    Customer customer = new Customer(UUID.randomUUID(), null, "John", "Doe", EMAIL);

    assertThat(customer.getPin()).isEmpty();
  }

  @Test
  void assignPinSetsPin() {
    Customer customer = new Customer(UUID.randomUUID(), null, "John", "Doe", EMAIL);

    customer.assignPin(PIN);

    assertThat(customer.getPin()).contains(PIN);
  }

  @Test
  void assignPinRejectsNull() {
    assertThatThrownBy(() -> newCustomer().assignPin(null))
        .isInstanceOf(NullPointerException.class);
  }
}

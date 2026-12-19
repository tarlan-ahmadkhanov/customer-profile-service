package az.tarlan.customerprofile.domain.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class Customer {
  private final UUID customerId;
  private Pin pin;
  private String firstName;
  private String lastName;
  private Email email;
  private CustomerStatus status;
  private final LocalDateTime createdAt;

  public Customer(UUID customerId, Pin pin, String firstName, String lastName, Email email) {
    this(customerId, pin, firstName, lastName, email, CustomerStatus.ACTIVE, LocalDateTime.now());
  }

  private Customer(
      UUID customerId,
      Pin pin,
      String firstName,
      String lastName,
      Email email,
      CustomerStatus status,
      LocalDateTime createdAt) {
    this.customerId = customerId;
    this.pin = pin;
    this.firstName = firstName;
    this.lastName = lastName;
    this.email = email;
    this.status = status;
    this.createdAt = createdAt;
  }

  /** Rebuilds an already persisted customer, keeping its stored status and creation time. */
  public static Customer restore(
      UUID customerId,
      Pin pin,
      String firstName,
      String lastName,
      Email email,
      CustomerStatus status,
      LocalDateTime createdAt) {
    return new Customer(customerId, pin, firstName, lastName, email, status, createdAt);
  }

  public void deactivate() {
    this.status = CustomerStatus.INACTIVE;
  }

  public void assignPin(Pin newPin) {
    this.pin = Objects.requireNonNull(newPin, "Pin cannot be null");
  }

  public void changeEmail(Email newEmail) {
    this.email = newEmail;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public Email getEmail() {
    return email;
  }

  public CustomerStatus getStatus() {
    return status;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public Optional<Pin> getPin() {
    return Optional.ofNullable(pin);
  }
}

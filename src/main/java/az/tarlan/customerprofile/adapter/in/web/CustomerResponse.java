package az.tarlan.customerprofile.adapter.in.web;

import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.CustomerStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record CustomerResponse(
    UUID customerId,
    String email,
    String firstName,
    String lastName,
    boolean hasPin,
    CustomerStatus status,
    LocalDateTime createdAt) {

  public static CustomerResponse from(Customer customer) {
    return new CustomerResponse(
        customer.getCustomerId(),
        customer.getEmail().value(),
        customer.getFirstName(),
        customer.getLastName(),
        customer.getPin().isPresent(),
        customer.getStatus(),
        customer.getCreatedAt());
  }
}

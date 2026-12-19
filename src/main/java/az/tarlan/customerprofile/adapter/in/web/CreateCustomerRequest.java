package az.tarlan.customerprofile.adapter.in.web;

import az.tarlan.customerprofile.application.port.in.CreateCustomerCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Pattern(regexp = "[A-Z0-9]{7}", message = "must be 7 characters: A-Z, 0-9") String pin) {

  public CreateCustomerCommand toCommand() {
    return new CreateCustomerCommand(email, firstName, lastName, pin);
  }
}

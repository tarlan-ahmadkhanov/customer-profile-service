package az.tarlan.customerprofile.application.port.in;

/** {@code pinValue} is optional: {@code null} or blank means that the pin is not provided. */
public record CreateCustomerCommand(
    String email, String firstName, String lastName, String pinValue) {}

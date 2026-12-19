package az.tarlan.customerprofile.application.port.in;

public record CreateCustomerCommand(
    String email, String firstName, String lastName, String pinValue) {}

package az.tarlan.customerprofile.domain.exception;

public class EmailAlreadyExistsException extends DomainException {
  public EmailAlreadyExistsException() {
    super("Customer with this email already exists");
  }
}

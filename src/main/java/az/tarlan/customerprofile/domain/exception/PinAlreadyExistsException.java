package az.tarlan.customerprofile.domain.exception;

public class PinAlreadyExistsException extends DomainException {
  public PinAlreadyExistsException() {
    super("Customer with this pin already exists");
  }
}

package az.tarlan.customerprofile.application.service;

import az.tarlan.customerprofile.application.port.in.CreateCustomerCommand;
import az.tarlan.customerprofile.application.port.in.CreateCustomerUseCase;
import az.tarlan.customerprofile.application.port.out.CustomerRepository;
import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Logging rules: email, pin and names are personal data and are never logged; customers are
 * referenced by {@code customerId} only.
 */
@Slf4j
@Service
public class CreateCustomerService implements CreateCustomerUseCase {
  static final String CREATED_METRIC = "customer.created";
  static final String REJECTED_METRIC = "customer.create.rejected";

  private final CustomerRepository customerRepository;
  private final MeterRegistry meterRegistry;

  public CreateCustomerService(CustomerRepository customerRepository, MeterRegistry meterRegistry) {
    this.customerRepository = customerRepository;
    this.meterRegistry = meterRegistry;
  }

  @Override
  public Mono<Customer> createCustomer(CreateCustomerCommand command) {
    Email email = new Email(command.email());
    Pin pin = toPin(command.pinValue());

    return customerRepository
        .findByEmail(email)
        .flatMap(existing -> Mono.<Customer>error(new EmailAlreadyExistsException()))
        .switchIfEmpty(Mono.defer(() -> ensurePinIsFree(pin)))
        .switchIfEmpty(
            Mono.defer(() ->
                customerRepository.save(
                    new Customer(
                        UUID.randomUUID(), pin, command.firstName(), command.lastName(), email))))
        .doOnSuccess(this::onCreated)
        .doOnError(this::onFailed);
  }

  private void onCreated(Customer customer) {
    if (customer == null) {
      return;
    }
    meterRegistry
        .counter(CREATED_METRIC, "pin", customer.getPin().isPresent() ? "yes" : "no")
        .increment();
    log.info("Customer created: customerId={}", customer.getCustomerId());
  }

  private void onFailed(Throwable error) {
    if (error instanceof EmailAlreadyExistsException) {
      reject("email_duplicate");
    } else if (error instanceof PinAlreadyExistsException) {
      reject("pin_duplicate");
    } else {
      meterRegistry.counter(REJECTED_METRIC, "reason", "error").increment();
      log.error("Customer creation failed", error);
    }
  }

  private void reject(String reason) {
    meterRegistry.counter(REJECTED_METRIC, "reason", reason).increment();
    log.warn("Customer creation rejected: reason={}", reason);
  }

  /** Emits an error if the pin is taken, otherwise completes empty. */
  private Mono<Customer> ensurePinIsFree(Pin pin) {
    if (pin == null) {
      return Mono.empty();
    }
    return customerRepository
        .findByPin(pin)
        .flatMap(existing -> Mono.<Customer>error(new PinAlreadyExistsException()));
  }

  private static Pin toPin(String value) {
    return value == null || value.isBlank() ? null : new Pin(value);
  }
}

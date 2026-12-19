package az.tarlan.customerprofile.application.port.out;

import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface CustomerRepository {
  Mono<Customer> save(Customer customer);

  Mono<Customer> findById(UUID customerId);

  Mono<Customer> findByEmail(Email email);

  Mono<Customer> findByPin(Pin pin);
}

package az.tarlan.customerprofile.application.port.in;

import az.tarlan.customerprofile.domain.model.Customer;
import reactor.core.publisher.Mono;

public interface CreateCustomerUseCase {
  Mono<Customer> createCustomer(CreateCustomerCommand command);
}

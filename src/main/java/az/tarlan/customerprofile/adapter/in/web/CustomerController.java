package az.tarlan.customerprofile.adapter.in.web;

import az.tarlan.customerprofile.application.port.in.CreateCustomerUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

  private final CreateCustomerUseCase createCustomerUseCase;

  public CustomerController(CreateCustomerUseCase createCustomerUseCase) {
    this.createCustomerUseCase = createCustomerUseCase;
  }

  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  public Mono<ResponseEntity<CustomerResponse>> create(
      @Valid @RequestBody CreateCustomerRequest request) {
    return Mono.defer(() -> createCustomerUseCase.createCustomer(request.toCommand()))
        .map(customer ->
            ResponseEntity.status(HttpStatus.CREATED).body(CustomerResponse.from(customer)));
  }
}

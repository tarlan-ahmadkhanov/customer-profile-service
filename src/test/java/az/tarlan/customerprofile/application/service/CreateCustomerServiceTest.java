package az.tarlan.customerprofile.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import az.tarlan.customerprofile.application.port.in.CreateCustomerCommand;
import az.tarlan.customerprofile.application.port.out.CustomerRepository;
import az.tarlan.customerprofile.domain.exception.DomainException;
import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.CustomerStatus;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class CreateCustomerServiceTest {

  private static final String EMAIL = "john@example.com";
  private static final String PIN = "AB12CD3";

  @Mock private CustomerRepository customerRepository;
  private SimpleMeterRegistry meterRegistry;
  private CreateCustomerService service;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    service = new CreateCustomerService(customerRepository, meterRegistry);
  }

  private double count(String metric, String tag, String value) {
    var counter = meterRegistry.find(metric).tag(tag, value).counter();
    return counter == null ? 0 : counter.count();
  }

  private CreateCustomerCommand command(String email, String pin) {
    return new CreateCustomerCommand(email, "John", "Doe", pin);
  }

  private Customer existingCustomer() {
    return new Customer(
        UUID.randomUUID(), new Pin(PIN), "Jane", "Roe", new Email("jane@example.com"));
  }

  private void stubSaveEchoesCustomer() {
    when(customerRepository.save(any(Customer.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
  }

  @Test
  void savesNewCustomerWithPin() {
    when(customerRepository.findByEmail(new Email(EMAIL))).thenReturn(Mono.empty());
    when(customerRepository.findByPin(new Pin(PIN))).thenReturn(Mono.empty());
    stubSaveEchoesCustomer();

    StepVerifier.create(service.createCustomer(command(EMAIL, PIN)))
        .assertNext(customer -> {
          assertThat(customer.getCustomerId()).isNotNull();
          assertThat(customer.getEmail()).isEqualTo(new Email(EMAIL));
          assertThat(customer.getPin()).contains(new Pin(PIN));
          assertThat(customer.getFirstName()).isEqualTo("John");
          assertThat(customer.getLastName()).isEqualTo("Doe");
          assertThat(customer.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        })
        .verifyComplete();

    assertThat(count(CreateCustomerService.CREATED_METRIC, "pin", "yes")).isEqualTo(1);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void savesNewCustomerWithoutPinAndDoesNotCheckPin(String blankPin) {
    when(customerRepository.findByEmail(new Email(EMAIL))).thenReturn(Mono.empty());
    stubSaveEchoesCustomer();

    StepVerifier.create(service.createCustomer(command(EMAIL, blankPin)))
        .assertNext(customer -> assertThat(customer.getPin()).isEmpty())
        .verifyComplete();

    verify(customerRepository, never()).findByPin(any());
  }

  @Test
  void normalizesEmailBeforeLookupAndSave() {
    when(customerRepository.findByEmail(new Email(EMAIL))).thenReturn(Mono.empty());
    stubSaveEchoesCustomer();

    StepVerifier.create(service.createCustomer(command("  John@Example.COM ", null)))
        .assertNext(customer -> assertThat(customer.getEmail().value()).isEqualTo(EMAIL))
        .verifyComplete();

    ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
    verify(customerRepository).save(captor.capture());
    assertThat(captor.getValue().getEmail().value()).isEqualTo(EMAIL);
  }

  @Test
  void failsWhenEmailAlreadyExists() {
    when(customerRepository.findByEmail(new Email(EMAIL)))
        .thenReturn(Mono.just(existingCustomer()));

    StepVerifier.create(service.createCustomer(command(EMAIL, PIN)))
        .expectError(EmailAlreadyExistsException.class)
        .verify();

    assertThat(count(CreateCustomerService.REJECTED_METRIC, "reason", "email_duplicate"))
        .isEqualTo(1);

    verify(customerRepository, never()).findByPin(any());
    verify(customerRepository, never()).save(any());
  }

  @Test
  void failsWhenPinAlreadyExists() {
    when(customerRepository.findByEmail(new Email(EMAIL))).thenReturn(Mono.empty());
    when(customerRepository.findByPin(new Pin(PIN))).thenReturn(Mono.just(existingCustomer()));

    StepVerifier.create(service.createCustomer(command(EMAIL, PIN)))
        .expectError(PinAlreadyExistsException.class)
        .verify();

    assertThat(count(CreateCustomerService.REJECTED_METRIC, "reason", "pin_duplicate"))
        .isEqualTo(1);

    verify(customerRepository, never()).save(any());
  }

  @Test
  void propagatesErrorFromSave() {
    when(customerRepository.findByEmail(new Email(EMAIL))).thenReturn(Mono.empty());
    when(customerRepository.save(any(Customer.class)))
        .thenReturn(Mono.error(new EmailAlreadyExistsException()));

    StepVerifier.create(service.createCustomer(command(EMAIL, null)))
        .expectError(DomainException.class)
        .verify();
  }

  @Test
  void rejectsInvalidEmailWithoutTouchingRepository() {
    CreateCustomerCommand invalid = command("not-an-email", PIN);

    assertThatThrownBy(() -> service.createCustomer(invalid))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Invalid email format");

    verifyNoInteractions(customerRepository);
  }

  @Test
  void rejectsInvalidPinWithoutTouchingRepository() {
    CreateCustomerCommand invalid = command(EMAIL, "123");

    assertThatThrownBy(() -> service.createCustomer(invalid))
        .isInstanceOf(IllegalArgumentException.class);

    verifyNoInteractions(customerRepository);
  }
}

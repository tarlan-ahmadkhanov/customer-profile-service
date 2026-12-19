package az.tarlan.customerprofile.adapter.out.persistence.repository;

import az.tarlan.customerprofile.application.port.out.CustomerRepository;
import az.tarlan.customerprofile.domain.exception.DomainException;
import az.tarlan.customerprofile.domain.exception.EmailAlreadyExistsException;
import az.tarlan.customerprofile.domain.exception.PinAlreadyExistsException;
import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.DatabaseClient.GenericExecuteSpec;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class CustomerPersistenceAdapter implements CustomerRepository {

  private static final String SELECT_CUSTOMER =
      "SELECT customer_id, pin, first_name, last_name, email, status, created_at FROM customers";

  private static final String UPSERT_CUSTOMER =
      """
      INSERT INTO customers (customer_id, pin, first_name, last_name, email, status, created_at)
      VALUES (:customerId, :pin, :firstName, :lastName, :email, :status, :createdAt)
      ON CONFLICT (customer_id) DO UPDATE SET
          pin        = EXCLUDED.pin,
          first_name = EXCLUDED.first_name,
          last_name  = EXCLUDED.last_name,
          email      = EXCLUDED.email,
          status     = EXCLUDED.status
      """;

  private final DatabaseClient databaseClient;
  private final CustomerRowMapper rowMapper;

  public CustomerPersistenceAdapter(DatabaseClient databaseClient, CustomerRowMapper rowMapper) {
    this.databaseClient = databaseClient;
    this.rowMapper = rowMapper;
  }

  @Override
  public Mono<Customer> findByEmail(Email email) {
    return databaseClient
        .sql(SELECT_CUSTOMER + " WHERE email = :email")
        .bind("email", email.value())
        .map((row, metadata) -> rowMapper.map(row))
        .one();
  }

  @Override
  public Mono<Customer> findById(UUID customerId) {
    return databaseClient
        .sql(SELECT_CUSTOMER + " WHERE customer_id = :customerId")
        .bind("customerId", customerId)
        .map((row, metadata) -> rowMapper.map(row))
        .one();
  }

  @Override
  public Mono<Customer> findByPin(Pin pin) {
    return databaseClient
        .sql(SELECT_CUSTOMER + " WHERE pin = :pin")
        .bind("pin", pin.value())
        .map((row, metadata) -> rowMapper.map(row))
        .one();
  }

  @Override
  public Mono<Customer> save(Customer customer) {
    GenericExecuteSpec spec =
        databaseClient
            .sql(UPSERT_CUSTOMER)
            .bind("customerId", customer.getCustomerId())
            .bind("firstName", customer.getFirstName())
            .bind("lastName", customer.getLastName())
            .bind("email", customer.getEmail().value())
            .bind("status", customer.getStatus().name())
            .bind("createdAt", customer.getCreatedAt());

    Pin pin = customer.getPin().orElse(null);
    spec = pin == null ? spec.bindNull("pin", String.class) : spec.bind("pin", pin.value());

    return spec.fetch()
        .rowsUpdated()
        .thenReturn(customer)
        .onErrorMap(DuplicateKeyException.class, CustomerPersistenceAdapter::translate)
        .doOnSuccess(saved -> log.debug("Customer saved: customerId={}", saved.getCustomerId()))
        .doOnError(
            e -> !(e instanceof DomainException),
            e -> log.error("Failed to save customer: customerId={}", customer.getCustomerId(), e));
  }

  private static RuntimeException translate(DuplicateKeyException e) {
    String message = String.valueOf(e.getMessage());
    return message.contains("uq_customer_pin")
        ? new PinAlreadyExistsException()
        : new EmailAlreadyExistsException();
  }
}

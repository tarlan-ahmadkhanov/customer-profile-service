package az.tarlan.customerprofile.adapter.out.persistence.repository;

import az.tarlan.customerprofile.domain.model.Customer;
import az.tarlan.customerprofile.domain.model.CustomerStatus;
import az.tarlan.customerprofile.domain.model.Email;
import az.tarlan.customerprofile.domain.model.Pin;
import io.r2dbc.spi.Row;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CustomerRowMapper {

  public Customer map(Row row) {
    String pin = row.get("pin", String.class);
    return Customer.restore(
        row.get("customer_id", UUID.class),
        pin == null ? null : new Pin(pin),
        row.get("first_name", String.class),
        row.get("last_name", String.class),
        new Email(row.get("email", String.class)),
        CustomerStatus.valueOf(row.get("status", String.class)),
        row.get("created_at", LocalDateTime.class));
  }
}

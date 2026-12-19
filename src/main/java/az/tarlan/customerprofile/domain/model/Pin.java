package az.tarlan.customerprofile.domain.model;

import java.util.Objects;

public record Pin(String value) {
  public Pin {
    Objects.requireNonNull(value, "Pin cannot be null");

    if (!value.matches("[A-Z0-9]{7}")) {
      throw new IllegalArgumentException(
          "Pin must be a 7-character string of uppercase letters and digits");
    }
  }
}

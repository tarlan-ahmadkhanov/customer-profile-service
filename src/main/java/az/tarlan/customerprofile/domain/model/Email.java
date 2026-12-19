package az.tarlan.customerprofile.domain.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Customer identifier. The value is normalized (trimmed, lower-case) so that uniqueness is
 * case-insensitive.
 */
public record Email(String value) {
  public Email {
    Objects.requireNonNull(value, "Email cannot be null");

    value = value.trim().toLowerCase(Locale.ROOT);

    if (!value.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
      throw new IllegalArgumentException("Invalid email format");
    }
  }
}

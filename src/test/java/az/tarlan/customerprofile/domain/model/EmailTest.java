package az.tarlan.customerprofile.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

  @ParameterizedTest
  @ValueSource(strings = {"a@b.com", "john.doe+tag@mail.example.org", "user_name-1@sub-domain.az"})
  void createsEmailFromValidValue(String value) {
    assertThat(new Email(value).value()).isEqualTo(value);
  }

  @Test
  void rejectsNull() {
    assertThatThrownBy(() -> new Email(null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("Email cannot be null");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "plainaddress",
        "@domain.com",
        "user@",
        "user @domain.com",
        "user@dom ain.com"
      })
  void rejectsInvalidValue(String value) {
    assertThatThrownBy(() -> new Email(value))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Invalid email format");
  }

  @Test
  void normalizesCaseAndSurroundingWhitespace() {
    assertThat(new Email("  John.Doe@Example.COM ").value()).isEqualTo("john.doe@example.com");
    assertThat(new Email("John@Example.com")).isEqualTo(new Email("john@example.com"));
  }
}

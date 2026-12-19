package az.tarlan.customerprofile.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PinTest {

  @ParameterizedTest
  @ValueSource(strings = {"AB12CD3", "1234567", "ABCDEFG", "0000000"})
  void createsPinFromValidValue(String value) {
    assertThat(new Pin(value).value()).isEqualTo(value);
  }

  @Test
  void rejectsNull() {
    assertThatThrownBy(() -> new Pin(null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("Pin cannot be null");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"", "123456", "12345678", "ab12cd3", "AB12 CD", "AB12CD!", " AB12CD", "AB12CD3\n"})
  void rejectsInvalidValue(String value) {
    assertThatThrownBy(() -> new Pin(value)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void pinsWithSameValueAreEqual() {
    assertThat(new Pin("AB12CD3")).isEqualTo(new Pin("AB12CD3"));
    assertThat(new Pin("AB12CD3")).isNotEqualTo(new Pin("AB12CD4"));
  }
}

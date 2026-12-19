package az.tarlan.customerprofile.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import az.tarlan.customerprofile.domain.model.CustomerStatus;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Guards the hand-written API contract against drift from the code: schema properties must match
 * the DTO records, the enum must match the domain enum, and all references must resolve.
 */
class OpenApiContractTest {

  private static Map<String, Object> spec;

  @BeforeAll
  @SuppressWarnings("unchecked")
  static void loadSpec() throws Exception {
    try (InputStream in =
        OpenApiContractTest.class.getResourceAsStream(
            "/static/openapi/customer-profile-api.yaml")) {
      assertThat(in).as("openapi file on classpath").isNotNull();
      spec = new Yaml().load(in);
    }
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object node, String... path) {
    Object current = node;
    for (String key : path) {
      current = ((Map<String, Object>) current).get(key);
      assertThat(current).as("path element '%s'", key).isNotNull();
    }
    return (Map<String, Object>) current;
  }

  @SuppressWarnings("unchecked")
  private static List<String> strings(Object node) {
    return (List<String>) node;
  }

  private static Set<String> components(Class<?> record) {
    return Arrays.stream(record.getRecordComponents())
        .map(RecordComponent::getName)
        .collect(Collectors.toSet());
  }

  @Test
  void isOpenApi3() {
    assertThat((String) spec.get("openapi")).startsWith("3.");
  }

  @Test
  void describesCreateCustomerOperationAndItsResponses() {
    Map<String, Object> post = map(spec, "paths", "/api/v1/customers", "post");

    assertThat(post.get("operationId")).isEqualTo("createCustomer");
    assertThat(map(post, "responses").keySet())
        .containsExactlyInAnyOrder("201", "400", "409", "415", "500");
  }

  @Test
  void requestSchemaMatchesRequestRecord() {
    Map<String, Object> schema = map(spec, "components", "schemas", "CreateCustomerRequest");

    assertThat(map(schema, "properties").keySet())
        .containsExactlyInAnyOrderElementsOf(components(CreateCustomerRequest.class));
    assertThat(strings(schema.get("required")))
        .containsExactlyInAnyOrder("email", "firstName", "lastName");
  }

  @Test
  void pinPatternMatchesDomainFormat() {
    String pattern =
        (String)
            map(spec, "components", "schemas", "CreateCustomerRequest", "properties", "pin")
                .get("pattern");

    assertThat("AB12CD3").matches(pattern);
    assertThat("1234567").matches(pattern);
    assertThat("ab12cd3").doesNotMatch(pattern);
    assertThat("AB12CD").doesNotMatch(pattern);
  }

  @Test
  void responseSchemaMatchesResponseRecord() {
    Map<String, Object> schema = map(spec, "components", "schemas", "CustomerResponse");

    assertThat(map(schema, "properties").keySet())
        .containsExactlyInAnyOrderElementsOf(components(CustomerResponse.class));
  }

  @Test
  void statusEnumMatchesDomainEnum() {
    assertThat(strings(map(spec, "components", "schemas", "CustomerStatus").get("enum")))
        .containsExactlyInAnyOrderElementsOf(
            Arrays.stream(CustomerStatus.values()).map(Enum::name).toList());
  }

  @Test
  void allReferencesResolve() {
    Set<String> refs = new java.util.HashSet<>();
    collectRefs(spec, refs);

    assertThat(refs).isNotEmpty();
    for (String ref : refs) {
      assertThat(ref).startsWith("#/");
      String[] path = ref.substring(2).split("/");
      map(spec, path); // fails if the target does not exist
    }
  }

  @SuppressWarnings("unchecked")
  private static void collectRefs(Object node, Set<String> refs) {
    if (node instanceof Map<?, ?> m) {
      m.forEach((k, v) -> {
        if ("$ref".equals(k)) {
          refs.add((String) v);
        } else {
          collectRefs(v, refs);
        }
      });
    } else if (node instanceof List<?> list) {
      list.forEach(item -> collectRefs(item, refs));
    }
  }
}

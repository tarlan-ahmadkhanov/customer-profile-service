package az.tarlan.customerprofile;

import org.springframework.boot.SpringApplication;

public class TestCustomerProfileServiceApplication {

  public static void main(String[] args) {
    SpringApplication.from(CustomerProfileServiceApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}

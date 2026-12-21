# Load DRL from an executable Spring Boot JAR

This example uses a shipping rule to show how Drools discovers rules in a packaged Spring Boot application.
Spring Boot stores `Shipping.drl` in `BOOT-INF/classes/org/acme/shipping/`. Its DRL package is
`org.acme.shipping`. The archive prefix belongs to the Spring Boot loader.

At startup, `ShippingApplication` uses the classpath KIE container to compile the packaged rules
and creates a session from `META-INF/kmodule.xml`. The application inserts the order total, fires
the matching rule and disposes of the session.

## Run the example

Use Java 17 or later and Maven 3.9.16 or later. From this directory, run

```sh
mvn clean verify
java -jar target/rules-boot-jar-springboot-example.jar 49
java -jar target/rules-boot-jar-springboot-example.jar 50
```

The first command after the build prints `Standard shipping for order total 49`.
The second prints `Free shipping for order total 50`. The default order total is 75.

The integration test checks the entry in the packaged JAR, launches that JAR and verifies
the result and the absence of a DRL package mismatch warning. Running from an IDE or using
`spring-boot:run` skips the archive layout that the test exercises.

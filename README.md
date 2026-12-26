# tacet-test

[![Maven Central](https://img.shields.io/maven-central/v/io.github.preludium28/tacet-test)](https://central.sonatype.com/artifact/io.github.preludium28/tacet-test)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue)](#installation)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

Fails your JUnit test when the code it runs writes a PESEL number (Polish national ID) to the logs or the console.

```java
@NoPeselInLogs
class PaymentServiceTest {

    @Test
    void rejectsExpiredCard() {
        service.pay(customer, expiredCard);
    }
}
```

If `pay` logs the customer's PESEL, the test fails and points to the line:

```
PESEL found in logs. The number is hidden here as [PESEL].
  ERROR com.example.PaymentService (PaymentService.java:42), in message: Payment failed for customer [PESEL]
```

[tacet](https://github.com/preludium28/tacet) masks PESEL numbers in production. tacet-test helps you find where they come from. You can use either one alone.

## Installation

Requires Java 17 or newer, JUnit 5 or 6, and Logback (the default in Spring Boot). Tested with Logback 1.5 and Spring Boot 4.1.

Maven:

```xml
<dependency>
    <groupId>io.github.preludium28</groupId>
    <artifactId>tacet-test</artifactId>
    <version>0.1.0</version>
    <scope>test</scope>
</dependency>
```

Gradle:

```groovy
testImplementation 'io.github.preludium28:tacet-test:0.1.0'
```

Keep it in the test scope, so that it never becomes part of your application.

## Usage

Put `@NoPeselInLogs` on a test class, a single test method, or a base class shared by many tests:

```java
import io.github.preludium28.tacet.test.NoPeselInLogs;

@NoPeselInLogs
abstract class BaseTest {
}
```

**Your test data must contain a valid PESEL**, for example `44051401359`. A made-up number such as `12345678901` has a wrong checksum, so it is not recognised as a PESEL.

## What it checks

Everything written during the test, in any thread:

- **Logback entries:** the message, the exception with its causes, MDC values and key-value pairs.
- **`System.out` and `System.err`**, including `printStackTrace()`.
- **Other logging libraries**, if they are routed to Logback. Spring Boot does this by default for `java.util.logging` and Log4j.

`@BeforeEach` and `@AfterEach` methods are covered too. With the annotation on a class, so are its `@BeforeAll` methods: the first test reports what they leaked.

It sees log entries before your appenders do. A PESEL is reported even if [tacet](https://github.com/preludium28/tacet) would mask it in the final log.

**Parallel tests are fine.** Logs are shared by all tests, so JUnit runs each annotated test alone. The rest still run in parallel.

**To check `DEBUG` logs as well**, turn that level on in your test configuration. In Spring Boot, for example: `logging.level.com.example=DEBUG`.

## Limitations

- **It only sees code that your tests run**, and only log levels that are turned on.
- **It does not see Spring Boot startup**, `@AfterAll` methods, or background threads that outlive the test.
- **It recognises only a PESEL written as 11 digits in a row**, not one split by spaces or hyphens.
- **It can report an ordinary number.** About 0.7% of random 11-digit numbers look like a valid PESEL. If your code logs random 11-digit IDs, a test may occasionally fail for no good reason.
- **It hides the PESEL only in its own error message.** Your normal test output is left as it is, so use made-up people in tests.

If the Logback configuration changes while a test is running, the test fails, because some entries may have been missed.

A passing test means that no PESEL was found in the output it saw. It is not proof of GDPR compliance.

## Is it safe to add?

- **It runs only in your tests**, never in production.
- **It adds one dependency: [tacet](https://github.com/preludium28/tacet)**, which has none of its own. JUnit and Logback stay at the versions your project already uses.
- **It does not open network connections or files**, and it does not change your logs, console output or configuration files. It listens to Logback, `System.out` and `System.err` during a test and restores them afterwards.
- **It is small.** The [whole source](src/main/java/io/github/preludium28/tacet/test) is five short files.

Check it yourself by listing the packages it uses:

```
mvn package
jdeps -verbose:package target/classes
```

You should see only basic JDK packages, JUnit, SLF4J, Logback and tacet. Packages marked `not found` belong to the libraries, not to the JDK.

## Verify the download

Every file on Maven Central is signed, and the SHA-256 checksums are listed in the [release notes](https://github.com/preludium28/tacet-test/releases).

```
curl -O https://repo1.maven.org/maven2/io/github/preludium28/tacet-test/0.1.0/tacet-test-0.1.0.jar
curl -O https://repo1.maven.org/maven2/io/github/preludium28/tacet-test/0.1.0/tacet-test-0.1.0.jar.asc

# Checksum: compare with the release notes (on Linux use sha256sum)
shasum -a 256 tacet-test-0.1.0.jar

# Signature
gpg --keyserver hkps://keyserver.ubuntu.com --recv-keys CEF066D036A6174B2A93A2F86429C4607DA8A336
gpg --verify tacet-test-0.1.0.jar.asc tacet-test-0.1.0.jar
```

The key is the same as for tacet: `CEF0 66D0 36A6 174B 2A93  A2F8 6429 C460 7DA8 A336`.

## Tests

```
mvn test
```

## License

[MIT](LICENSE)

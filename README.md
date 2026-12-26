# tacet-test

[![Maven Central](https://img.shields.io/maven-central/v/io.github.preludium28/tacet-test)](https://central.sonatype.com/artifact/io.github.preludium28/tacet-test)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue)](#installation)
[![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

Fails your JUnit test when the code it runs logs a PESEL number (Polish national ID).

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

Requires Java 17 or newer, JUnit 5 and Logback (the default in Spring Boot). Tested with Logback 1.5.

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

Every Logback entry written during the test, including `@BeforeEach` and `@AfterEach` methods of the test class, in any thread:

- the message,
- the exception, with its causes,
- MDC values,
- key-value pairs.

It sees entries before your appenders do. A PESEL is reported even if [tacet](https://github.com/preludium28/tacet) would mask it in the final log.

## Limitations

- **It only sees code that your tests run.**
- **It only sees enabled log levels.** If `DEBUG` is off in tests, a PESEL logged at `DEBUG` goes unnoticed.
- **It does not see entries written before or after the test**, such as Spring Boot startup, `@BeforeAll` methods, or background threads that outlive the test.
- **Do not combine it with parallel tests.** Logback is shared, so a PESEL logged by one test can fail another.
- **It can report an ordinary number.** About 0.7% of random 11-digit numbers look like a valid PESEL. If your code logs random 11-digit IDs, a test may occasionally fail for no good reason.
- **It does not see `System.out`** or other logging libraries.
- **It hides the PESEL only in its own error message.** Your normal test log is left as it is, so use made-up people in tests.

If the Logback configuration changes while a test is running, the test fails, because some entries may have been missed.

A passing test means that no PESEL was found in the entries it saw. It is not proof of GDPR compliance.

## Is it safe to add?

- **It runs only in your tests**, never in production.
- **It adds one dependency: [tacet](https://github.com/preludium28/tacet)**, which has none of its own. JUnit and Logback stay at the versions your project already uses.
- **It does not open network connections or files**, and it does not change your logs or logging configuration files. It adds a listener to Logback before each test and removes it afterwards.
- **It is small.** The [whole source](src/main/java/io/github/preludium28/tacet/test) is three short files.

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

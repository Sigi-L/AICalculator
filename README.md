# AI Calculator

Java 21 / Maven / Spring Boot REST calculator with four operations, runtime
configuration, validation, and trace-ID logging.

- Git repository: `https://github.com/Sigi-L/AICalculator`
- Postman collection (from project root): `postman/AICalculator.postman_collection.json`

## Run

Requires JDK 21 and Maven 3.6.3+. Set `JAVA_HOME` to JDK 21; confirm `mvn -version`.
From the project root:

```bash
mvn clean verify
java -jar target/aicalculator-0.0.1-SNAPSHOT.jar
```

Alternatively use `mvn spring-boot:run`; stop with Ctrl+C. Base URL:
`http://127.0.0.1:8080`. The workspace-local JDK `.tools/jdk-21` is not submitted.
In IntelliJ, select JDK 21 for the project and Maven runner.

## Structure

Under `com.sigi.aicalculator`: `config`, `controller` (DTOs in `controller.dto`),
`service`, `model`, `validation`, `exception`, and `logging` (including the request
filter). Tests mirror these responsibilities under `src/test/java`.
Services remain independent of HTTP.

## Requests

No authentication is required. GET `/api/config` returns current settings and
read-only calculation requirements. PATCH changes only supplied settings.

Update configuration (leaves `DIVISION_SCALE` unchanged):

```bash
curl --request PATCH 'http://127.0.0.1:8080/api/config' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"MAX_INTEGER_DIGITS":3,"MAX_FRACTION_DIGITS":2,"LOG_LEVEL":"DEBUG"}'
```

Calculate:

```bash
curl --request POST 'http://127.0.0.1:8080/api/calculations' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"left":"12.50","operation":"+","right":"-2"}'
```

Returns `{"result":"10.5"}`. Operations: `+`, `-`, `*`, `/`. Operands are decimal
strings with an optional minus; scientific notation, commas, spaces, and leading
plus signs are rejected. Leading integer zeros are ignored; fractional zeros count.
`BigDecimal` keeps addition/subtraction/multiplication exact; division uses
`HALF_UP`. Results trim trailing zeros and use plain notation. Input limits do not
restrict results. Invalid input/division by zero returns HTTP 400 with corrections;
unexpected failures return a generic 500. Standard HTTP statuses are preserved.

## Configuration and logging

Defaults are in `src/main/resources/application.properties`:

| Property | API field | Default | Allowed |
|---|---|---:|---|
| `calculator.max-integer-digits` | `MAX_INTEGER_DIGITS` | 12 | 1–1000 |
| `calculator.max-fraction-digits` | `MAX_FRACTION_DIGITS` | 6 | 0–100 |
| `calculator.division-scale` | `DIVISION_SCALE` | 10 | 0–100 |
| `calculator.log-level` | `LOG_LEVEL` | INFO | DEBUG, INFO, WARN, ERROR |
| `calculator-input.max-operand-length` | Startup only | 1200 | 1–1200 |
| `request-logging.max-payload-length` | Startup only | 2048 | 64–16384 |

Updates are atomic, immediate, and in memory; restarting reloads startup settings.
Numeric settings require integers, log levels uppercase strings. Nulls, unknown
fields, empty updates, and invalid values are rejected without applying changes.
`requirements` is read-only. Invalid startup settings prevent startup. Override
properties with JAR arguments, for example `--server.port=8081`.

Application logs use DEBUG for technical diagnostics, INFO for summaries, WARN
for client failures, and ERROR for server failures. The configured level filters
these events. Trace IDs appear in logs, `X-Trace-Id` headers, and error JSON.
Previews are bounded/encoded; credentials, query values, and raw malformed bodies
are excluded. Java/parser internals stay out of user-facing errors.

## Tests and Postman

The JUnit 5 suite has **348 passing cases**, using explicit test settings:

| Area | Cases | Main coverage |
|---|---:|---|
| Arithmetic and requirements | 59 | Operations, rounding, formatting, operand bounds |
| Validation | 85 | Formats, digit limits, configuration types/ranges |
| Startup | 42 | Binding, missing/invalid values, boundaries |
| Configuration service | 14 | Partial updates, concurrency, rollback/recovery, restart |
| HTTP API | 114 | Contracts, friendly errors, strict JSON, runtime changes |
| Logging | 34 | Trace correlation, redaction, levels, truncation, cleanup |

Reports: `target/surefire-reports/`. Line/branch coverage percentage is not measured.
Import the collection using the path above, adjust `baseUrl`, and run the **whole
collection from 01**. Its **Config (7)** and **Calculator (10)** folders contain
17 cases. Scripts apply test settings, verify calculations/errors/rollback, and
restore the original configuration, including its log level.

## AI usage

**OpenAI Codex** assisted throughout development in this chat. The developer
provided the exam requirements, clarified behavior, reviewed design proposals,
and approved each implementation scope before changes were made.

Codex helped define number formats, limits, rounding, API contracts, error
responses, runtime configuration, and logging. It proposed the package structure,
implemented the approved Java/Maven application, and created/refined JUnit 5 and
Postman checks. It also investigated verification failures, improved diagnostics
following developer feedback, and maintained documentation.

AI output was checked through Maven tests, packaged-application HTTP checks, and
execution of exported Postman scripts using a temporary JavaScript harness.
Repository setup/publication was performed only with explicit approval. The
developer retains responsibility for final code review and acceptance.

`Transcript.txt` is the single conversation record of prompts, responses,
feedback, approvals, decisions, and verification notes. `AGENTS.md` contains the
working agreement. ZIP packaging and further Git updates require separate approval.

## Future improvement — not implemented

Add a simple UI for the calculator.

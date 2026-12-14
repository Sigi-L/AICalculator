# AI Calculator

Java 21 / Maven / Spring Boot REST calculator with four operations, configurable
input limits, automated tests, and trace-ID logging. Services handle arithmetic
and validation independently of HTTP; configuration uses immutable snapshots.

## Build and run

Requires **JDK 21** and **Maven 3.6.3+**. Set `JAVA_HOME` to JDK 21 and confirm
`mvn -version`. From the project root:

```bash
mvn clean verify
java -jar target/aicalculator-0.0.1-SNAPSHOT.jar
```

Alternatively: `mvn spring-boot:run`. Base URL: `http://127.0.0.1:8080`; stop with
Ctrl+C. This workspace has a local JDK at `.tools/jdk-21`, excluded from submission.
Select JDK 21 for IntelliJ's project SDK and Maven runner.
JUnit 5 tests cover calculations, validation/errors, configuration/concurrency,
and logging, using explicit test settings. Reports: `target/surefire-reports/`.

## API

Use `Content-Type: application/json`; no authentication is required.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/calculations` | Calculate with two operands and one operation |
| GET | `/api/config` | Read effective runtime settings |
| PATCH | `/api/config` | Update supplied fields; return full configuration |

```json
{"left":"12.50","operation":"+","right":"-2"}
```

Returns `{"result":"10.5"}`. Supported operations: `+`, `-`, `*`, `/`.
Operands are strings with digits, an optional minus, and an optional decimal
fraction. Scientific notation, commas, spaces, and leading plus signs are rejected.
Leading integer zeros are ignored; fractional trailing zeros count.
`BigDecimal` keeps three operations exact; division uses `HALF_UP` rounding.
Results trim trailing zeros, use plain notation, and are not restricted by input limits.

Errors identify fields, corrections, and limits/allowed values. Technical parser
reasons and Java class names stay in trace-linked logs; syntax errors include useful line/column details. Invalid inputs and
division by zero return HTTP 400. Unexpected failures return a generic 500 and
are logged with a stack trace; standard HTTP statuses are preserved.

## Configuration and logs

Startup values: `src/main/resources/application.properties`.

| Property | Runtime API field | Default | Range |
|---|---|---:|---|
| `calculator.max-integer-digits` | `MAX_INTEGER_DIGITS` | 12 | 1–1000 |
| `calculator.max-fraction-digits` | `MAX_FRACTION_DIGITS` | 6 | 0–100 |
| `calculator.division-scale` | `DIVISION_SCALE` | 10 | 0–100 |
| `calculator-input.max-operand-length` | Startup only | 1200 | 1–1200 |
| `request-logging.max-payload-length` | Startup only | 2048 | 64–16384 |

PATCH example: `{"MAX_FRACTION_DIGITS":4}`. Values must be JSON integers;
nulls, unknown fields, and empty updates are rejected. Invalid patches change
nothing. Updates are atomic and in memory; restarting reloads startup settings.
GET and successful PATCH responses also include read-only `requirements`: required
fields (`left`, `operation`, `right`), operators, digit/length limits, and computed
operand bounds. Bounds account for sign/decimal-point length. Send only writable
settings in PATCH. Each response/calculation uses one snapshot. Invalid startup
settings prevent startup.
Override properties with JAR arguments such as `--server.port=8081`.

Console logs include inputs, results/errors, status, duration, and a trace ID,
also returned in `X-Trace-Id` headers and error JSON `traceId`. Previews are safely
encoded and marked when truncated. Headers/cookies/query values and malformed raw
bodies are excluded; unknown configuration values are redacted. Context is cleaned up.

## Postman

Import [the collection](postman/AICalculator.postman_collection.json) and adjust
`baseUrl`. Its **Config** and **Calculator** folders contain 15 cases. Run the
**whole collection**, starting at 01: scripts sequence setup → calculations →
rollback checks → restore. Snapshots/restoration use writable settings only.
Assertions cover responses, requirements, friendly errors, and trace IDs.

## AI usage

AI assisted with requirements, design, code, tests, and documentation; the developer
provided feedback and approved each step. [Transcript.txt](Transcript.txt) records
the conversation; [AGENTS.md](AGENTS.md) contains the working agreement.
Repository: [Sigi-L/AICalculator](https://github.com/Sigi-L/AICalculator).
ZIP packaging remains a separate approval step.

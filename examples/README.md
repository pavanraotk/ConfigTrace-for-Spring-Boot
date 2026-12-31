# Example projects

Synthetic Spring Boot configuration for trying ConfigTrace and taking screenshots. None of it comes
from a real system. Only configuration files are included: ConfigTrace reads configuration files and
never builds or runs the application.

| Project | Shows |
|---|---|
| `payments-service` | Every origin (inherited, override, profile-only, absent), relaxed binding across `apiUrl`/`api-url`/`api_url`, `.properties` beating `.yml`, a placeholder, an empty value and a masked password |
| `broken-service` | Diagnostics: invalid YAML, a list, multi-document YAML and `spring.config.import` |
| `multi-module-service` | Manual comparison: three `application.yml` files (main, unit test, component test) in different folders, and `stub-limits.properties`, a file automatic mode does not read |

Open one in a sandbox IDE with the plugin installed:

```sh
./gradlew :intellij-plugin:runIdeExample                            # payments-service
./gradlew :intellij-plugin:runIdeExample -Pexample=broken-service
./gradlew :intellij-plugin:runIdeExample -Pexample=multi-module-service
```

For `multi-module-service`, set **Compare** to **Selected files (manual)**, click **Select files…**, add these files and rename the columns
(the defaults are Main, Test and componenttest Test):

| File | Column name to enter |
|---|---|
| `src/main/resources/application.yml` | Main |
| `src/test/resources/application.yml` | Unit Test |
| `componenttest/src/test/resources/application.yml` | Component Test |

The engine's tests use their own copies in `core/src/test/resources/fixtures/`, so the examples can
change without breaking the expected test output.

# Example projects

Synthetic Spring Boot configuration for trying ConfigTrace and taking screenshots. None of it comes
from a real system. Only `src/main/resources` is included: ConfigTrace reads configuration files and
never builds or runs the application.

| Project | Shows |
|---|---|
| `payments-service` | Every origin (inherited, override, profile-only, absent), relaxed binding across `apiUrl`/`api-url`/`api_url`, `.properties` beating `.yml`, a placeholder, an empty value and a masked password |
| `broken-service` | Diagnostics: invalid YAML, a list, multi-document YAML and `spring.config.import` |

Open one in a sandbox IDE with the plugin installed:

```sh
./gradlew :intellij-plugin:runIdeExample                            # payments-service
./gradlew :intellij-plugin:runIdeExample -Pexample=broken-service
```

The engine's tests use their own copies in `core/src/test/resources/fixtures/`, so the examples can
change without breaking the expected test output.

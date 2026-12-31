ConfigTrace: independent file comparison (values as declared in each file; no inheritance or runtime overrides applied). Main = src/main/resources/application.yml; Unit Test = src/test/resources/application.yml; Component Test = componenttest/src/test/resources/application.yml; Stub limits = componenttest/src/test/resources/stub-limits.properties

| Property | Main | Unit Test | Component Test | Stub limits | Status |
| --- | --- | --- | --- | --- | --- |
| logging.level.root | INFO | DEBUG | DEBUG | Absent | Different, Absent |
| payment.api-url | https://payments.example.com | http://localhost:9999 | http://localhost:9999 | http://localhost:9999 | Different |
| payment.timeout | 5000 | 1000 | Absent | 250 | Different, Absent |
| server.port | 8080 | 0 | 9090 | 9090 | Different |
| spring.application.name | checkout-service | checkout-service | checkout-service | Absent | Absent |
| spring.datasource.password | ****** | ****** | ****** | Absent | Different, Absent |
| spring.datasource.url | jdbc:postgresql://localhost:5432/checkout | jdbc:h2:mem:checkout | jdbc:postgresql://localhost:15432/checkout | Absent | Different, Absent |
| wiremock.port | Absent | Absent | 9999 | Absent | Absent |

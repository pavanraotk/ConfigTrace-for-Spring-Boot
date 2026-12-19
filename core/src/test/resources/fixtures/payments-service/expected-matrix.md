ConfigTrace: payments-service (values reflect supported local configuration files only)

| Property | Base | dev | prod | uat | Status |
| --- | --- | --- | --- | --- | --- |
| feature.new-checkout | false | true (override) | "" (override) | false (inherited) | Different |
| logging.level.root | Absent | DEBUG (profile-only) | Absent | Absent | Absent |
| management.endpoints.web.base-path | /manage | /manage (inherited) | /manage (inherited) | /manage (inherited) | Same |
| payment.api-url | https://sandbox.example.com | https://dev.example.com (override) | ${PAYMENT_API_URL} (override) | https://sandbox.example.com (inherited) | Different |
| payment.retry.max-attempts | 3 | 3 (inherited) | 3 (inherited) | 3 (inherited) | Same |
| payment.timeout | 5000 | 5000 (inherited) | 30000 (override) | 5000 (override) | Different |
| server.port | 8081 | 8081 (inherited) | 8081 (inherited) | 8081 (inherited) | Same |
| spring.application.name | payments | payments (inherited) | payments (inherited) | payments (inherited) | Same |
| spring.datasource.password | ****** | ****** (inherited) | ****** (override) | ****** (inherited) | Different |
| spring.datasource.url | jdbc:postgresql://localhost:5432/payments | jdbc:postgresql://localhost:5432/payments (inherited) | jdbc:postgresql://prod-db:5432/payments (override) | jdbc:postgresql://localhost:5432/payments (inherited) | Different |

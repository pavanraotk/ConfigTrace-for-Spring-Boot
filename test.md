ConfigTrace: independent file comparison (values as declared in each file; no inheritance or runtime overrides applied). multi-module-service Main = examples/multi-module-service/src/main/resources/application.yml; multi-module-service Test = examples/multi-module-service/src/test/resources/application.yml; componenttest Test = examples/multi-module-service/componenttest/src/test/resources/application.yml

| Property | multi-module-service Main | multi-module-service Test | componenttest Test | Status |
| --- | --- | --- | --- | --- |
| logging.level.root | INFO | DEBUG | DEBUG | Different |

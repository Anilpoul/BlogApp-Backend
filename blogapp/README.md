# BlogApp backend

Java 21, Spring Boot 3.5.15 and PostgreSQL. Run from this Maven directory. See [local setup](docs/LOCAL_SETUP.md) before starting an existing installation. Startup applies Liquibase automatically.

- [API and compatibility](docs/API_DOCUMENTATION.md)
- [Architecture](docs/ARCHITECTURE.md) and [database design](docs/DATABASE_DESIGN.md)
- [Testing](docs/TESTING.md)
- [AI integration boundaries](docs/AI_INTEGRATION.md)
- [Implementation plan](docs/IMPLEMENTATION_PLAN.md) and [current progress](docs/PROGRESS.md)

InkMind includes publishing, image storage, reader preferences, discovery and an optional Spring AI writing assistant. Ordinary blogging works without an AI credential. See the [backend OpenAI configuration and Postman checks](docs/AI_INTEGRATION.md).

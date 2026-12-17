# Spring Boot REST API: Hexagonal Architecture and JWT Security

[![build](https://github.com/juan-pablo-marin/SpringBootRest/actions/workflows/build.yml/badge.svg)](https://github.com/juan-pablo-marin/SpringBootRest/actions/workflows/build.yml)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6DB33F?logo=springsecurity&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)

A REST API for manufacturers and products, built with **hexagonal architecture (ports and adapters)** and secured with **self-issued JWTs**: RSA-signed access tokens with refresh tokens and scope-based authorization.

## Highlights

- **Hexagonal architecture.** Each domain (`maker`, `product`) has its own `domain`, `application` (input and output ports, use cases) and `infrastructure` (REST and persistence adapters). The business logic does not depend on Spring MVC or JPA.
- **JWT authentication.**
  - `POST /token` issues access and refresh tokens signed with **RSA (RS256)** through Spring Security's OAuth2 Resource Server.
  - Authorization is **scope-based** (`SCOPE_USER`, `SCOPE_ADMIN`) with `@PreAuthorize`.
  - No keys are stored in the repository: if none are configured, an RSA key pair is generated at startup.
- **Consistent API responses.** A `ResponseBodyAdvice` wraps every response in `{status, data, metadata}`. A global exception handler maps errors to the right HTTP status.
- **MapStruct** maps between entities and DTOs, plus **pagination** and **keyword search**.
- **OpenAPI / Swagger UI** documents every endpoint and its required scope.
- **Integration tests** for the full security flow, running on an in-memory H2 database.
- **Docker:** multi-stage image and a Compose file with MySQL.

## Architecture

```mermaid
flowchart LR
    subgraph infrastructure
      rest[REST controllers<br/>adapters in]
      jpa[JPA repositories<br/>adapters out]
    end
    subgraph application
      in[Input ports<br/>use cases]
      svc[Services]
      out[Output ports]
    end
    subgraph domain
      model[Model, DTOs, mappers]
    end
    rest --> in --> svc --> out
    jpa -. implements .-> out
    svc --> model
    jpa --> db[(MySQL)]
```

```text
entities/makerEntitie/
├── domain/            model, DTOs, MapStruct mappers
├── application/
│   ├── ports/in/      GetAllUseCase, GetByIdUseCase, FilterWordUseCase, ...
│   ├── ports/out/     MakerOutputPort
│   └── service/       use case implementations
└── infrastructure/
    └── adapters/      REST controller (in), JPA persistence adapter (out)
```

## Getting started

### With Docker

```bash
docker compose up -d --build
```

### Locally

Requirements: JDK 21+ and MySQL 8.

```bash
./mvnw spring-boot:run    # uses DB_URL, DB_USER_NAME and DB_PASSWORD, defaults to local MySQL
```

Swagger UI: <http://localhost:8080/swagger-ui.html>

## Try it

Demo users are in memory: `user` / `1234` (USER) and `user3` / `1234` (USER and ADMIN).

```bash
# 1. Get a token
TOKEN=$(curl -s -X POST "http://localhost:8080/token?grantType=password&username=user3&password=1234&withRefreshToken=true" \
  | jq -r .data.accessToken)

# 2. Call a protected endpoint
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/maker/getAll
```

| Method | Endpoint | Scope |
|---|---|---|
| POST | `/token` (`grantType=password` or `refreshToken`) | public |
| GET | `/api/maker/getAll`, `/api/maker/get/{id}` | USER |
| GET | `/api/maker/listAll?page=&size=` (paginated) | ADMIN |
| GET | `/api/maker/filter/{word}` | ADMIN |
| POST / PUT / DELETE | `/api/maker/save`, `/update/{id}`, `/delete/{id}` | ADMIN / USER |
| GET / POST | `/api/product/...` | authenticated |

## Testing

```bash
./mvnw test
```

`SecurityIntegrationTest` boots the full application on H2 and checks that:

- valid credentials get an access token and a refresh token;
- a wrong password returns **401**, not 500;
- requests without a token, or with a tampered one, are rejected with **401**;
- a `USER` token can read but cannot write (**403**);
- a refresh token can be exchanged for a new access token.

GitHub Actions runs the build and the tests on every push.

## Configuration

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/rest_api_db?createDatabaseIfNotExist=true` | JDBC URL |
| `DB_USER_NAME` / `DB_PASSWORD` | `root` / `root` | Database credentials |
| `RSA_PUBLICKEY` / `RSA_PRIVATEKEY` | *(generated at startup)* | Optional PEM key locations, e.g. `file:/keys/pub.pem`. Set them so tokens survive restarts. |

## Branch history

The project grew in stages, and the commit history shows that evolution: a classic MVC layered API with manual mapping, then MapStruct, then the move to hexagonal architecture, and finally JWT security and pagination.

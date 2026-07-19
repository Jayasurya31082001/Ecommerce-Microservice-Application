# UserAuthService

## Overview
UserAuthService is a standalone microservice responsible for managing user accounts and identity metadata. It provides APIs for user registration, profile retrieval, profile updates, soft deletions, and accounts reactivation. It acts as the identity verification provider for downstream services like the `OrderService`.

## Tech Stack
- **Java 17**
- **Spring Boot 4.1.0** (Web MVC, Validation)
- **Spring Data JPA** + **Hibernate**
- **MySQL 8.0**
- **Spring Security Crypto** (`BCryptPasswordEncoder` for secure hashing)
- **Springdoc OpenAPI v2.8.9** (Swagger UI documentation)
- **Maven** build system

## Architecture & Key Design Decisions
- **Database-per-Service**: Operates independently with its own database (`userauth_db`), preventing schema sharing and runtime dependencies.
- **Audited Soft Deletion**: Utilizes a `State` enum (`ACTIVE`, `INACTIVE`) in the `BaseModel` class combined with Spring Data JPA auditing. Soft deletes keep records in the database for auditing and historical relational integrity while filtering them from active logic.
- **Account Reactivation Pattern**: When creating a user (`POST /v1/user`), if the email matches an existing but `INACTIVE` user account, the service reactivates the account, updates the username and password, and changes the state to `ACTIVE` instead of throwing a duplicate exception.
- **Security Posture**: Employs `BCryptPasswordEncoder` to hash user passwords before storage. Note that the codebase currently does not implement session token generation (e.g., JWT) or authentication filter chains. Authentication verification is treated as an id-validation step via REST.

## API Endpoints
All endpoints are prefixed with `/v1/user`.

| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/v1/user` | Creates a new user or reactivates an inactive account | No |
| `GET` | `/v1/user` | Retrieves a list of all active users (non-paginated) | No |
| `GET` | `/v1/user/pagination` | Retrieves a page of active users; supports `page`, `size`, and `sort` query parameters | No |
| `GET` | `/v1/user/{id}` | Retrieves user profile by unique ID | No |
| `PUT` | `/v1/user/{id}` | Updates user information (encrypts new passwords if provided) | No |
| `DELETE` | `/v1/user/{id}` | Soft-deletes user (marks state as `INACTIVE`) | No |

## Data Model
The database schema consists of a single mapped entity hierarchy:

```mermaid
classDiagram
    class BaseModel {
        +Long id
        +State state
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
    }
    class User {
        +String username
        +String email
        +String password
    }
    class State {
        <<enumeration>>
        ACTIVE
        INACTIVE
    }
    BaseModel <|-- User
    User --> State
```

- **BaseModel**: Provides auto-incrementing ID (`id`), standard audits (`createdAt`, `updatedAt` via Hibernate annotations), and lifecycle state tracking (`state`).
- **User**: Stores the user's login username, unique email address index, and BCrypt-hashed password.

## Setup & Run Instructions

### Prerequisites
- JDK 17
- Maven 3.9+
- MySQL 8.0 running locally on port 3306 or 3309

### Environment Variables
Configure the following in your shell or IDE run configuration:
- `SERVER_PORT`: Port to run the service (defaults to `8091`)
- `SPRING_DATASOURCE_URL`: JDBC connection URL (e.g., `jdbc:mysql://localhost:3309/userauth_db`)
- `SPRING_DATASOURCE_USERNAME`: MySQL user
- `SPRING_DATASOURCE_PASSWORD`: MySQL password

### Build and Run
Build the executable JAR:
```bash
mvn clean package
```

Run the application:
```bash
mvn spring-boot:run
```
The service will start on port `8091`. The Swagger UI is accessible at `http://localhost:8091/swagger-ui.html`.

## Testing
The service contains JUnit tests verifying context load setup.

Run the test suite:
```bash
mvn test
```

## Folder Structure
```
UserAuthService/
├── pom.xml                                 # Maven dependencies and plugin builds
├── Dockerfile                              # Multi-stage Docker build config
└── src/
    ├── main/
    │   ├── java/com/example/userauthservice/
    │   │   ├── Configuration/
    │   │   │   └── UserConfig.java         # Hashing & password encoding bean configs
    │   │   ├── Controller/
    │   │   │   ├── GlobalExceptionController.java # Global REST exception handler mapping
    │   │   │   └── UserController.java     # User REST endpoints exposed to client/internal
    │   │   ├── DTO/
    │   │   │   ├── UserRequestDTO.java     # User inputs validations request payloads
    │   │   │   └── UserResponseDTO.java    # Sanitized user profiles response payloads
    │   │   ├── Exception/
    │   │   │   └── UserNotFoundException.java
    │   │   ├── Model/
    │   │   │   ├── BaseModel.java          # JPA parent class mapping audit/IDs
    │   │   │   ├── State.java              # Entity lifecycle state enumeration
    │   │   │   └── User.java               # Persistent database entity mapping
    │   │   ├── Repository/
    │   │   │   └── UserRepository.java     # Database queries and operations access layer
    │   │   ├── Service/
    │   │   │   ├── IUserService.java       # User business logic contract
    │   │   │   └── UserServiceImpl.java    # Registration, update, soft-delete implementation
    │   │   └── UserAuthServiceApplication.java # Spring Boot entry point
    │   └── resources/
    │       └── application.properties      # Defaults datasource and endpoints configs
    └── test/
        └── java/com/example/userauthservice/
            └── UserAuthServiceApplicationTests.java # Context loading verification
```

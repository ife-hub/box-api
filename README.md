# 📦 Box API

A Spring Boot REST API for managing smart delivery boxes — complete with item loading, battery tracking, state management, and camera support.

---

## Table of Contents

- [Overview](#overview)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [API Reference](#api-reference)
- [Business Rules](#business-rules)
- [Swagger / OpenAPI](#swagger--openapi)
- [Running Tests](#running-tests)

---

## Overview

The Box API models a fleet of smart delivery boxes. Each box has:

- A **state machine** governing its lifecycle (`IDLE → LOADING → LOADED → DELIVERING → DELIVERED → RETURNING → IDLE`)
- A **battery** that drains during delivery and return operations
- Up to **two cameras**
- A **collection of items**, each with a name, weight, and unique code

The API exposes endpoints to create and manage boxes and items, track battery levels, enforce weight limits, and automate box selection for loading.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2.10 |
| Persistence | Spring Data JPA + MySQL |
| In-memory DB (tests) | H2 |
| Auth | Keycloak |
| API Docs | SpringDoc OpenAPI (Swagger UI) |
| Build | Maven |
| Utilities | Lombok |

---

## Project Structure

```
src/
├── main/
│   └── java/org/vaadin/box/
│       ├── controller/
│       │   └── BoxController.java       # REST endpoints
│       ├── entity/
│       │   ├── BoxEntity.java
│       │   ├── BatteryEntity.java
│       │   ├── CameraEntity.java
│       │   ├── ItemEntity.java
│       │   ├── BoxState.java            # State enum
│       │   └── ItemRequest.java         # DTO for batch requests
│       ├── repository/
│       │   ├── BoxRepository.java
│       │   ├── BatteryRepository.java
│       │   └── ItemRepository.java
│       └── service/
│           ├── BoxService.java
│           └── ItemService.java
└── test/
    └── java/org/vaadin/box/service/
        ├── BoxServiceTest.java
        └── ItemServiceTest.java
```

---

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.8+
- MySQL 8+ (or use H2 for local testing)
- Keycloak instance (optional for local dev)

### Clone and Build

```bash
git clone https://github.com/your-org/box-api.git
cd box-api
mvn clean install -DskipTests
```

### Run (Development)

```bash
mvn spring-boot:run
```

The API will be available at `http://localhost:8080`.

### Run (Production)

```bash
mvn package -Pproduction
java -jar target/box-api-1.0-SNAPSHOT.jar
```

---

## Configuration

Create or update `src/main/resources/application.properties`:

```properties
# Database
spring.datasource.url=jdbc:mysql://localhost:3306/boxdb
spring.datasource.username=your_user
spring.datasource.password=your_password
spring.jpa.hibernate.ddl-auto=update

# Keycloak (optional)
keycloak.realm=your-realm
keycloak.auth-server-url=http://localhost:8180/auth
keycloak.resource=box-api
keycloak.public-client=true

# Server
server.port=8080
```

For local/test environments without MySQL, H2 is included as a runtime dependency and can be configured as:

```properties
spring.datasource.url=jdbc:h2:mem:testdb
spring.datasource.driver-class-name=org.h2.Driver
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
```

---

## API Reference

All endpoints are prefixed with `/api`.

### Box Endpoints

| Method | Path | Description |
|---|---|---|
| `POST` | `/boxes` | Create a new empty box |
| `GET` | `/boxes` | List all boxes |
| `GET` | `/boxes/available` | List all IDLE (available) boxes |
| `GET` | `/boxes/{id}` | Get a specific box by ID or txref |
| `DELETE` | `/boxes/{id}` | Delete an IDLE box |
| `GET` | `/boxes/{id}/state` | Get current box state |
| `PATCH` | `/boxes/{id}/state?newState=` | Transition box to a new state |
| `POST` | `/boxes/{id}/seal` | Seal a LOADING box (→ LOADED) |
| `POST` | `/boxes/{id}/unseal` | Unseal a LOADED box (→ LOADING) |

### Battery Endpoints

| Method | Path | Description |
|---|---|---|
| `GET` | `/boxes/{id}/battery` | Get battery level |
| `PATCH` | `/boxes/{id}/battery/charge?amount=` | Charge battery by an amount (1–100) |
| `PATCH` | `/boxes/{id}/battery/charge/full` | Charge battery to 100% |
| `PATCH` | `/boxes/{id}/battery/drain?amount=` | Drain battery by an amount |

### Box Items Endpoints

| Method | Path | Description |
|---|---|---|
| `GET` | `/boxes/{id}/items` | List all items in a box |
| `GET` | `/boxes/{id}/items/count` | Count items in a box |
| `GET` | `/boxes/{id}/items/weight` | Get total weight of items in a box |
| `POST` | `/boxes/{id}/items/{itemId}` | Add an existing item to a box |
| `POST` | `/boxes/{id}/items` | Add multiple existing items (body: list of IDs) |
| `DELETE` | `/boxes/{id}/items/{itemId}` | Remove an item from a box |
| `POST` | `/boxes/{id}/items/create?name=&weight=&code=` | Create and add a new item |
| `POST` | `/boxes/{id}/items/create/batch` | Create and add multiple new items |
| `POST` | `/boxes/auto/items/create?name=&weight=&code=` | Auto-select a box and add a new item |
| `POST` | `/boxes/auto/items/create/batch` | Auto-select a box and add multiple items |

### Item Endpoints

| Method | Path | Description |
|---|---|---|
| `POST` | `/items?name=&weight=&code=` | Create a standalone item |
| `GET` | `/items` | List all items |
| `GET` | `/items/{id}` | Get item by ID, code, or name |
| `GET` | `/items/search?name=` | Search items by name |
| `PATCH` | `/items/{id}/name?newName=` | Update item name |
| `PATCH` | `/items/{id}/weight?newWeight=` | Update item weight |
| `PATCH` | `/items/{id}/code?newCode=` | Update item code |
| `DELETE` | `/items/{id}` | Delete an item (must not be in a box) |

Boxes can be identified by their numeric **ID** or their string **txref** (e.g. `BOX-A1B2C3D4`) in all path variables.

---

## Business Rules

### Box State Machine

```
IDLE → LOADING → LOADED → DELIVERING → DELIVERED → RETURNING → IDLE
                 ↑______↓             ↑_________________________↓
```

- A box must be in `LOADING` state to add or remove items.
- A box must have items (weight > 0) to be sealed (`LOADING → LOADED`).
- Delivery drains 30% battery; returning from a failed delivery drains 20%; completing the return drains another 30%.
- Battery must be above 25% to enter `LOADING` state.

### Weight Limits

- Maximum box weight: **500g**.
- Adding items or updating item weights that would breach this limit is rejected.

### Item Codes

- Item codes must be **unique** across all items.
- Items currently loaded in a box cannot be deleted or moved without being removed first.

---

## Swagger / OpenAPI

This project uses [SpringDoc OpenAPI](https://springdoc.org/) (`springdoc-openapi-starter-webmvc-ui`), which is already included in `pom.xml`.

### Accessing Swagger UI

Once the application is running, navigate to:

```
http://localhost:8080/swagger-ui/index.html
```

The raw OpenAPI JSON spec is available at:

```
http://localhost:8080/v3/api-docs
```

### Customizing the API Documentation

To add metadata (title, version, description), create a configuration bean:

```java
// src/main/java/org/vaadin/box/config/OpenApiConfig.java

package org.vaadin.box.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI boxApiOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Box API")
                        .version("1.0")
                        .description("REST API for managing smart delivery boxes, items, batteries, and state transitions.")
                        .contact(new Contact()
                                .name("Your Team")
                                .email("team@example.com")));
    }
}
```

### Annotating Your Controller (Optional but Recommended)

Use Swagger annotations to enrich your endpoint documentation:

```java
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@Tag(name = "Boxes", description = "Operations for managing delivery boxes")
@RestController
@RequestMapping("/api")
public class BoxController {

    @Operation(
        summary = "Create a new box",
        description = "Creates a new empty box in IDLE state with a full battery.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Box created successfully"),
        }
    )
    @PostMapping("/boxes")
    public ResponseEntity<BoxEntity> createBox() { ... }
}
```

### Disabling Swagger in Production

Add this to your `application-production.properties` to restrict Swagger in production:

```properties
springdoc.api-docs.enabled=false
springdoc.swagger-ui.enabled=false
```

---

## Running Tests

Unit tests use JUnit 5 and Mockito. No database is required.

```bash
# Run all tests
mvn test

# Run a specific test class
mvn test -Dtest=BoxServiceTest

# Run integration tests
mvn verify -Pit
```

Test coverage includes:

- `BoxServiceTest` — box lifecycle, state transitions, battery operations, item management
- `ItemServiceTest` — item resolution, creation, weight/code updates, deletion guards
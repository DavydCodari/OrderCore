# OrderCore

OrderCore is a REST API for the core of an online ordering system. It brings together customer accounts, a product catalog, shopping carts, order checkout, and simulated payments in a Java and Spring Boot application backed by PostgreSQL.

The project demonstrates backend development across API design, authentication and authorization, relational data modeling, database migrations, transactional business logic, validation, and automated testing. It is a backend service; no storefront or frontend is included.

## Features

- **Accounts and security:** register and log in with email and password, maintain an HTTP session, update profile details, and close an account. Passwords are hashed with Argon2. Spring Security enforces authentication, roles, and CSRF protection.
- **Product catalog:** public paginated browsing of visible products; administrators can create, update, and inspect products, including hidden ones.
- **Shopping cart:** a cart is created on registration. Customers can add visible products, change quantities, remove items, and clear the cart. A product can appear only once in a cart.
- **Orders:** checkout creates an order from the current cart, verifies product visibility and available stock, records item prices and quantities, and clears the cart. Customers can view and filter their orders, cancel eligible orders, and confirm delivery.
- **Payments:** a transactional payment simulation records attempts and determines success from the order total. Customers can view their payments; administrators can view all payments.
- **Persistence and reliability:** Flyway manages the PostgreSQL schema; Hibernate validates it at startup. Transaction boundaries, database constraints, and locking help protect important operations.
- **Developer tooling:** OpenAPI/Swagger UI, a Gradle wrapper, JUnit tests, JaCoCo coverage reports, and a GitHub Actions pull request workflow.

## Technology

| Area | Technology |
| --- | --- |
| Language and build | Java 25, Gradle Kotlin DSL, Gradle Wrapper |
| Application | Spring Boot 4.2, Spring MVC, Spring Data JPA |
| Security | Spring Security, session cookies, CSRF, Argon2 |
| Data | PostgreSQL, Flyway, Hibernate |
| API documentation | springdoc OpenAPI / Swagger UI |
| Testing | JUnit, Spring test support, JaCoCo |

## Getting started

### Prerequisites

- JDK **25**, available on `PATH` or configured through `JAVA_HOME`. Verify with `java -version`.
- A running PostgreSQL server and a database user able to create and modify tables.
- Internet access for the Gradle wrapper to download Gradle and dependencies on the first build. A separate Gradle installation is not required.
- Git if cloning the repository, and `curl` for the optional API walkthrough.

### 1. Get the code

Clone the repository or download and extract it, then open a terminal in its root directory. The commands below assume the root contains `build.gradle.kts` and `gradlew`.

### 2. Create the database

The default configuration connects to database `order_core` on `localhost:5432` as user `postgres`. For example, using a PostgreSQL account with permission to create databases:

```sql
CREATE DATABASE order_core;
```

Start PostgreSQL before starting the application. If your server, database, or user differs from the defaults, override the corresponding Spring Boot properties, for example with `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` environment variables.

### 3. Configure credentials

Copy `.env.example` to `.env` in the project root and set your PostgreSQL password:

```properties
DB_PASSWORD=your-local-postgres-password
```

The file is imported as Java properties, not as a shell script: omit shell-style quotes and escape backslashes as `\\`. The `.env` file is Git-ignored. Alternatively, set `DB_PASSWORD` as an environment variable; it takes precedence over the file. Do not commit credentials.

For an IDE run configuration, use `com.davyd.ordercore.OrderCore` as the main class and the project root as the working directory so the `.env` import can be found.

### 4. Start the application

macOS/Linux:

```bash
./gradlew bootRun
```

Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

On startup, Flyway applies migrations from `src/main/resources/db/migration`, then Hibernate validates the schema. The default base URL is `http://localhost:8080`. Try `GET http://localhost:8080/product` to check the public catalog; a new database initially has no products.

For a packaged build, run `./gradlew bootJar` (Windows: `.\gradlew.bat bootJar`) and start the generated executable JAR in `build/libs` with `java -jar <jar-file>` from the project root.

## Authentication and your first requests

The API uses a `JSESSIONID` session cookie, not a bearer token. Before each state-changing request, send the CSRF token returned by `GET /auth/csrf` in the response's indicated header, along with the same session cookie. Registration and login also require a CSRF token. Authentication changes the session and invalidates the previous CSRF token, so fetch a new one afterward. Logout is `POST /auth/logout` and also requires a token.

The following example uses a Unix-like shell, `curl`, and `jq`. It creates a customer and keeps the cookie in `cookies.txt`:

```bash
BASE=http://localhost:8080
TOKEN=$(curl -s -c cookies.txt -b cookies.txt "$BASE/auth/csrf" | jq -r .token)
curl -i -c cookies.txt -b cookies.txt -X POST "$BASE/auth/register" \
  -H 'Content-Type: application/json' -H "X-CSRF-TOKEN: $TOKEN" \
  -d '{"name":"Alex Example","email":"alex@example.com","password":"a-long-example-password"}'

# Registration signs the new customer in; obtain a fresh token for later writes.
TOKEN=$(curl -s -c cookies.txt -b cookies.txt "$BASE/auth/csrf" | jq -r .token)
curl -b cookies.txt "$BASE/auth/me"
curl -b cookies.txt "$BASE/cart"
curl "$BASE/product?page=0&size=20"
```

Registration requires a name, a valid email address, and a password of 17–255 characters. For an existing account, fetch a token and use `POST /auth/login` with `email` and `password`, then fetch a fresh token. Keep the cookie jar private: it represents the authenticated session. If automatic login after registration fails, the account may still have been created; log in separately.

New registrations have the `CUSTOMER` role. Product administration requires `ADMIN`; there is currently no public administrator provisioning endpoint or seeded administrator. Consequently, a fresh database has neither an administrator nor products ready for a complete checkout demonstration.

## API overview

Unless marked public, endpoints require an authenticated session. State-changing requests also require a valid CSRF token. IDs in paths refer to the relevant resource.

| Area | Method and path | Purpose |
| --- | --- | --- |
| Authentication | `GET /auth/csrf` | Get a CSRF token and header name; public |
| Authentication | `POST /auth/register`, `POST /auth/login` | Register or authenticate; public |
| Authentication | `GET /auth/me`, `POST /auth/logout` | Current profile and logout |
| Account | `PATCH /user/me/name`, `/email`, `/password` | Update the current account |
| Account | `DELETE /user/me` | Close account with current password |
| Products | `GET /product`, `GET /product/{id}` | Browse visible products; public |
| Products | `GET /product/admin`, `GET /product/admin/{id}` | Browse all products; admin |
| Products | `POST /product`, `PATCH /product/{id}` | Create or update products; admin |
| Cart | `GET /cart` | View the current cart |
| Cart | `POST /cart/items` | Add an item using `productId` and `quantity` |
| Cart | `PATCH /cart/items/{itemId}`, `DELETE /cart/items/{itemId}` | Change quantity or remove an item |
| Cart | `DELETE /cart/items` | Clear the cart |
| Orders | `POST /orders` | Create an order from the current cart |
| Orders | `GET /orders`, `GET /orders/{id}` | List or view the customer's orders |
| Orders | `PATCH /orders/{id}/cancel`, `PATCH /orders/{id}/deliver` | Cancel or confirm delivery when eligible |
| Payments | `POST /orders/{orderId}/payments` | Create a simulated payment for the customer's order |
| Payments | `GET /payments`, `GET /payments/{id}` | View payments; admins can view all |
| Payments | `PATCH /payments/{id}/cancel` | Cancel an eligible pending payment |

Product and order lists accept zero-based `page` and `size` parameters and are ordered by ID. Orders optionally accept `orderStatus`. Payments accept `status` and `sort` (supported fields: `id`, `price`, `currency`, `createdAt`; for example `sort=createdAt,desc`). Payment sorting defaults to ID and uses ID to break ties.

The generated API description is available at `/v3/api-docs`, and Swagger UI at `/swagger-ui/index.html`. The current security configuration requires an authenticated session for these paths. Sign in through the API in the same browser session before opening them. The API validates request bodies and returns appropriate HTTP status codes for errors such as invalid input, unauthorized access, missing resources, and conflicting operations.

## Order and payment behavior

An order starts as `CREATED`. It can be cancelled in that state. A successful simulated payment moves it to `PROCESSING`, after which the customer can confirm delivery and move it to `DELIVERED`. Checkout checks stock but does not reserve or decrement it.

To pay for a `CREATED` order, send `POST /orders/{orderId}/payments` with a body such as `{"amount":25.00,"currency":"EUR"}`, the session cookie, and a CSRF token. A successful creation returns `201 Created` with the payment and a `Location` header pointing to `/payments/{id}`.

The payment service creates a `PENDING` attempt and immediately compares the submitted amount with the sum of the order item prices multiplied by their quantities. An amount at least equal to the total produces `COMPLETED`; a lower amount produces `FAILED` and permits another attempt. The supplied three-letter currency is recorded, but order prices have no currency to compare or convert. No real funds are checked or transferred. Since processing is synchronous, the pending state is not externally observable during a normal creation transaction.

Closing an account requires the current password and removes its credentials and cart. The user record, orders, and payments are retained.

## Current limitations

- No payment provider, currency conversion, stock reservation/decrement, frontend, or administrator bootstrap is included.
- This is a development configuration. Review deployment settings, secrets, transport security, session management, and operational requirements before exposing the service publicly.

## Tests and coverage

Run the test suite from the project root:

```bash
./gradlew test
```

On Windows use `.\gradlew.bat test`. The test task generates JaCoCo HTML and XML reports. Open `build/reports/jacoco/test/html/index.html` for the HTML report. The GitHub Actions workflow runs tests on pull requests and uploads the coverage reports.

## Project structure

```text
src/main/java/com/davyd/ordercore/
  auth/       Registration, login, and credentials
  security/   Security configuration and authenticated principal
  user/       User profiles and account management
  product/    Product catalog
  cart/       Shopping carts and items
  order/      Checkout, orders, and order items
  payment/    Payment simulation and queries
  common/     Shared configuration, validation, and error handling
src/main/resources/db/migration/  Versioned Flyway migrations
src/test/                          Automated tests
docs/diagrams/                     Editable data and dependency diagrams (.drawio)
.github/workflows/                 CI configuration
```

The code is organized by domain. Controllers expose HTTP endpoints, services implement business rules and transactions, repositories provide persistence, and DTOs define API input and output. The diagrams in `docs/diagrams` can be opened with draw.io.

## Troubleshooting

- **Database connection or authentication fails:** confirm PostgreSQL is running, `order_core` exists, the configured username and password are correct, and `.env` is in the working directory. Check for an overriding environment variable.
- **Schema validation fails:** check the Flyway startup logs and database permissions. Schema changes belong in new Flyway migrations; Hibernate is configured to validate rather than create or update tables.
- **A write returns 403:** retain the session cookie, send the CSRF token in the header indicated by `/auth/csrf`, and obtain a fresh token after registration or login. Admin endpoints also require the admin role.
- **A protected request returns 401:** authenticate and send the current `JSESSIONID` cookie. Swagger and OpenAPI endpoints are protected too.
- **Gradle cannot find Java 25 or download dependencies:** check `JAVA_HOME`, `java -version`, and network access, then rerun the wrapper.

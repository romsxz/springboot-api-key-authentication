# Spring Boot API Key Authentication

Internal service-to-service authentication using API keys — built with **Java 17**, **Spring Boot 3**, **Spring Security**, and documented with **Swagger UI**.

---

## Architecture Overview

```
Request ──► ApiKeyAuthFilter ──► validates SHA-256 hash ──► sets SecurityContext
               │ (fail)
               └──► 401 JSON response
```

| Component | Responsibility |
|---|---|
| `ApiKeyAuthFilter` | `OncePerRequestFilter` — reads `X-API-Key` header, validates hash, populates `SecurityContextHolder` |
| `ApiKeyServiceImpl` | Creates keys (SHA-256 hash stored), validates, revokes, deletes |
| `ApiKeyController` | Management REST endpoints — protected by a master key (`X-Master-Key`) |
| `ServiceController` | Example protected endpoints — require a valid API key |
| `SecurityConfig` | Stateless Spring Security chain — plugs in the filter |
| `OpenApiConfig` | Springdoc/Swagger UI with `ApiKeyAuth` and `MasterKeyAuth` security schemes |

---

## Security Design

- **Raw key is shown only once** at creation time; only its SHA-256 hash is stored in the database.
- Keys have a **status** (`ACTIVE`, `REVOKED`, `EXPIRED`) and an optional **expiry date**.
- The `lastUsedAt` timestamp is updated on every successful authentication (audit trail).
- The **master key** controls key management; store it in a secret manager (e.g., HashiCorp Vault, AWS Secrets Manager) in production — never commit it to source control.

---

## Running the Application

### Prerequisites
- Java 17+
- Maven 3.8+

### Start

```powershell
mvn spring-boot:run
```

The app starts on **http://localhost:8080**.

---

## Swagger UI

Open **http://localhost:8080/swagger-ui.html** in your browser.

### Authorize in Swagger

1. Click the **Authorize** button (top-right of Swagger UI).
2. Enter `master-secret-change-in-production` in **MasterKeyAuth** to use management endpoints.
3. Enter a service API key in **ApiKeyAuth** to call protected service endpoints.

---

## Prerequisites for cURL Examples

The cURL commands below pipe output through [`jq`](https://jqlang.github.io/jq/) for pretty-printed JSON. Install it first:

| OS | Command |
|---|---|
| **Windows (Chocolatey)** | `choco install jq` |
| **Windows (Scoop)** | `scoop install jq` |
| **macOS (Homebrew)** | `brew install jq` |
| **Ubuntu / Debian** | `sudo apt-get install jq` |
| **Fedora / RHEL** | `sudo dnf install jq` |

> If you prefer not to install `jq`, simply remove the `| jq .` part from each command — the response will still be returned as raw JSON.

> **Windows note:** The commands below use `Invoke-RestMethod` (built into PowerShell — no install needed)
> which avoids all JSON quoting issues with `curl.exe` on Windows.
> `curl.exe` commands are also provided for each step as an alternative.

---

## Quick Start — Windows PowerShell

### 1. Create an API key

**Option A — Invoke-RestMethod (recommended):**
```powershell
$response = Invoke-RestMethod -Method POST `
  -Uri "http://localhost:8080/api/v1/keys" `
  -Headers @{ "X-Master-Key" = "master-secret-change-in-production" } `
  -ContentType "application/json" `
  -Body '{"name": "payment-service", "description": "Used by the payment microservice"}'

$response | ConvertTo-Json -Depth 5
```

**Option B — curl.exe** (use `--% ` to stop PowerShell from mangling the JSON):
```powershell
curl.exe --% -s -X POST http://localhost:8080/api/v1/keys -H "X-Master-Key: master-secret-change-in-production" -H "Content-Type: application/json" -d "{\"name\": \"payment-service\", \"description\": \"Used by the payment microservice\"}" | jq .
```

**Response (save the `rawKey` — it is shown only once):**
```json
{
  "metadata": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "name": "payment-service",
    "keyPrefix": "svckey_*******",
    "status": "ACTIVE",
    "createdAt": "2026-03-13T10:00:00Z",
    "expiresAt": null,
    "lastUsedAt": null,
    "description": "Used by the payment microservice"
  },
  "rawKey": "svckey_<base64-random-value>"
}
```

### 2. Call a protected endpoint

**Invoke-RestMethod:**
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/service/ping" `
  -Headers @{ "X-API-Key" = "svckey_<your-key-here>" } | ConvertTo-Json
```

**curl.exe:**
```powershell
curl.exe -s http://localhost:8080/api/v1/service/ping `
  -H "X-API-Key: svckey_<your-key-here>" | jq .
```

**Response:**
```json
{
  "message": "pong",
  "authenticatedAs": "payment-service",
  "timestamp": "2026-03-13T10:01:00Z"
}
```

### 3. List all keys

**Invoke-RestMethod:**
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/keys" `
  -Headers @{ "X-Master-Key" = "master-secret-change-in-production" } | ConvertTo-Json -Depth 5
```

**curl.exe:**
```powershell
curl.exe -s http://localhost:8080/api/v1/keys `
  -H "X-Master-Key: master-secret-change-in-production" | jq .
```

### 4. Revoke a key

**Invoke-RestMethod:**
```powershell
Invoke-RestMethod -Method PATCH `
  -Uri "http://localhost:8080/api/v1/keys/<id>/revoke" `
  -Headers @{ "X-Master-Key" = "master-secret-change-in-production" } | ConvertTo-Json
```

**curl.exe:**
```powershell
curl.exe -s -X PATCH http://localhost:8080/api/v1/keys/<id>/revoke `
  -H "X-Master-Key: master-secret-change-in-production" | jq .
```

### 5. Delete a key

**Invoke-RestMethod:**
```powershell
Invoke-RestMethod -Method DELETE `
  -Uri "http://localhost:8080/api/v1/keys/<id>" `
  -Headers @{ "X-Master-Key" = "master-secret-change-in-production" }
```

**curl.exe:**
```powershell
curl.exe -s -X DELETE http://localhost:8080/api/v1/keys/<id> `
  -H "X-Master-Key: master-secret-change-in-production"
```

---

## Error Responses

All errors follow this standard JSON structure:

```json
{
  "status": 401,
  "error": "INVALID_API_KEY",
  "message": "The provided API key is invalid or has been revoked.",
  "path": "/api/v1/service/data",
  "timestamp": "2026-03-13T10:00:00Z"
}
```

| Error Code | HTTP | Cause |
|---|---|---|
| `MISSING_API_KEY` | 401 | `X-API-Key` header absent or blank |
| `INVALID_API_KEY` | 401 | Key not found or revoked |
| `EXPIRED_API_KEY` | 401 | Key is past its `expiresAt` date |
| `DUPLICATE_KEY_NAME` | 409 | Key name already exists |
| `API_KEY_NOT_FOUND` | 404 | Key id not found for management ops |
| `VALIDATION_ERROR` | 400 | Request body validation failed |

---

## Running Tests

```powershell
# All tests (unit + integration)
mvn test

# Unit tests only
mvn test "-Dtest=ApiKeyServiceImplTest,ApiKeyAuthFilterTest"

# Integration tests only
mvn test "-Dtest=ApiKeyAuthApplicationTests"
```

### Test Coverage

| Test Class | Type | What it covers |
|---|---|---|
| `ApiKeyServiceImplTest` | Unit (Mockito) | create, validate, list, revoke, delete — all branches |
| `ApiKeyAuthFilterTest` | Unit (Mockito + MockMvc) | valid key, missing header, invalid key, expired key, JSON body |
| `ApiKeyControllerTest` | Slice (`@WebMvcTest`) | all management endpoints, master key validation |
| `ServiceControllerTest` | Slice (`@WebMvcTest`) | protected endpoints with/without auth |
| `ApiKeyAuthApplicationTests` | Integration (`@SpringBootTest`) | full happy-path + negative paths + Swagger |

---

## H2 Console (development only)

Access the in-memory database at **http://localhost:8080/h2-console**

- JDBC URL: `jdbc:h2:mem:apikeydb`
- Username: `sa`
- Password: *(empty)*

---

## Master Key

The default master key is defined in `application.yml`:

```yaml
app:
  api-key:
    master-key: ${MASTER_KEY:master-secret-change-in-production}
```

Override it with an environment variable so the real secret never lives in source code:

```powershell
# PowerShell
$env:MASTER_KEY="your-strong-secret"; mvn spring-boot:run
```

---

## Production Checklist

- [ ] Replace H2 with PostgreSQL / MySQL
- [ ] Store master key in a secret manager (e.g., HashiCorp Vault, AWS Secrets Manager)
- [ ] Enable HTTPS (TLS)
- [ ] Add rate limiting per API key
- [ ] Set `spring.jpa.show-sql=false`
- [ ] Disable H2 console (`spring.h2.console.enabled=false`)
- [ ] Consider key rotation strategy

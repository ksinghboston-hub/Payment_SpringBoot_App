# WexPaymentApp — Corporate Payments Transaction API
# Kulbir Singh - ksinghboston@gmail.com

A Spring Boot REST API for storing and retrieving purchase transactions with real-time currency conversion via the US Treasury Reporting Rates of Exchange API.

---

## Prerequisites

| Tool | Version | Download |
|------|---------|----------|
| Java JDK | 17 or higher | https://adoptium.net |
| Maven | 3.8 or higher | https://maven.apache.org/download.cgi |

Verify your installation:
```bash
java -version    # should show 17.x.x
mvn -version     # should show 3.8.x or higher
```

---

## Run the Application

```bash
mvn spring-boot:run
```

The server starts on **http://localhost:8080**

---

## Run the Tests

```bash
mvn test
```

---

## API Endpoints

### 1. Store a Purchase Transaction

**POST** `/api/transactions`

**Request body:**
```json
{
  "description": "Office supplies",
  "transactionDate": "2024-03-15",
  "purchaseAmount": 42.50
}
```

**Success response (201 Created):**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "description": "Office supplies",
  "transactionDate": "2024-03-15",
  "purchaseAmount": 42.50
}
```

**Field rules:**
- `description` — required, max 50 characters
- `transactionDate` — required, format: `YYYY-MM-DD`
- `purchaseAmount` — required, positive number, max 2 decimal places

---

### 2. Retrieve a Transaction with Currency Conversion

**GET** `/api/transactions/{id}?currency={currencyName}`

The `currency` parameter must match the currency name exactly as it appears in the [Treasury API](https://fiscaldata.treasury.gov/datasets/treasury-reporting-rates-exchange/treasury-reporting-rates-of-exchange) — for example: `Euro`, `Canadian Dollar`, `Japanese Yen`.

**Example:**
```
GET /api/transactions/550e8400-e29b-41d4-a716-446655440000?currency=Euro
```

**Success response (200 OK):**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "description": "Office supplies",
  "transactionDate": "2024-03-15",
  "originalAmountUsd": 42.50,
  "exchangeRate": 0.915,
  "convertedAmount": 38.89,
  "targetCurrency": "Euro"
}
```

**Error responses:**
| Status | Meaning |
|--------|---------|
| 400 | Invalid input (missing field, bad format) |
| 404 | Transaction ID not found |
| 422 | No exchange rate available within 6 months of the purchase date |

---

## Inspect the Database (Local Only)

While the app is running, open your browser and go to:

http://localhost:8081/h2-console

- **JDBC URL:** `jdbc:h2:mem:paymentdb`
- **Username:** `sa`
- **Password:** *(leave blank)*

This lets you see the transactions table and run SQL queries directly.

---

## Project Structure

```
src/
  main/java/com/wex/payment/
    PaymentApplication.java        ← app entry point
    config/
      AppConfig.java               ← Spring bean configuration
    controller/
      TransactionController.java   ← HTTP endpoints
    service/
      TransactionService.java      ← business logic
    repository/
      TransactionRepository.java   ← database access
    model/
      Transaction.java             ← database entity (table definition)
    dto/
      TransactionRequest.java      ← what callers send us
      TransactionResponse.java     ← what we send back (Req #1)
      ConvertedTransactionResponse.java ← what we send back (Req #2)
    client/
      TreasuryApiClient.java       ← calls the Treasury exchange rate API
    exception/
      GlobalExceptionHandler.java  ← converts exceptions to JSON error responses
      ResourceNotFoundException.java ← thrown when a transaction ID is not found

  test/java/com/wex/payment/
    service/
      TransactionServiceTest.java            ← unit tests for business logic
    controller/
      TransactionControllerTest.java         ← unit tests for HTTP layer
    PaymentApplicationIntegrationTest.java   ← end-to-end integration tests
```

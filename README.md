# Etiqa+ eMoney & Payout Management System

A layered Spring Boot Web MVC application built with Spring Data JPA (Hibernate), MySQL, Thymeleaf, and Tailwind CSS. It implements customer claim payout submissions, eMoney wallet withdrawals, transaction tracking, and multi-format financial statement exports.

## Modules & Features

### Module 1 — Customer Payout Management
- **UC005: User Transaction Portal (`/portal`)** — Centralized navigation hub with a live Payout Progress Dashboard, status filtering, date/amount sorting, and detailed request views (`/portal/requests/{id}`).
- **UC003: Request Payout (`/payout/new`)** — Claim submission form enforcing active wallet/policy checks, RM 10.00 minimum, RM 10,000.00 cumulative payout cap, bank account management (`/bank-accounts/new`), and mandatory supporting document uploads (PDF/JPG/PNG) with server-side MIME, size, and magic-byte validation.
- **UC004: Withdraw Funds (`/withdraw`)** — Transfers funds from an active eMoney wallet to a personal bank account using the Active Wallet Validation Endpoint (`/withdraw/validate-wallet`), atomic `@Transactional` balance deduction, ledger logging, and Realtime Notification Popups.

### Module 2 — Financial Management & Compliance
- **UC01: Wallet Balance & Transaction History (`/wallet`)** — Real-time balance card, month/year filtering, split Disbursements vs. Withdrawals tables, active Pending Requests list, and an interactive Chart.js Spent/Day bar chart.
- **UC02: Generate Financial Report (`/reports`)** — Live JSON preview (`/reports/preview`) filtered by month, year, and category (`Claims/Credits`, `Payouts`, `Withdrawals`), with downloadable exports (`/reports/export`) in **PDF**, **Excel (`.xlsx`)**, **Word (`.docx`)**, and **XML**.

---

## Tech Stack
- **Backend:** Java 21, Spring Boot, Spring Web MVC, Spring Data JPA (Hibernate)
- **Database:** MySQL 8+ / 9+
- **Frontend:** Thymeleaf, Tailwind CSS (custom Etiqa theme tokens), Chart.js
- **Document Generation:** OpenPDF, Apache POI (`poi-ooxml`)
- **Testing:** JUnit 5, Spring MockMvc

---

## Prerequisites
- **Java JDK 21** installed and configured in `PATH`
- **MySQL Server** running locally on port `3306`

---

## Local Setup & Running the App

### 1. Clone the Repository
```bash
git clone <your-repository-url>
cd etiqaplus
```

### 2. Create the MySQL Database
Open your MySQL client and create the empty schema (Hibernate automatically generates all 7 tables on first startup):
```sql
CREATE DATABASE etiqa_payout_db;
```

### 3. Configure Database Credentials (`application.properties`)
`src/main/resources/application.properties` is intentionally excluded from Git via `.gitignore` so local database passwords are never exposed.

1. Copy the safe template file:
   - **Windows (PowerShell):**
     ```powershell
     Copy-Item src\main\resources\application.properties.example src\main\resources\application.properties
     ```
   - **macOS / Linux:**
     ```bash
     cp src/main/resources/application.properties.example src/main/resources/application.properties
     ```
2. Open `src/main/resources/application.properties` and replace `YOUR_MYSQL_PASSWORD` with your local MySQL password:
   ```properties
   spring.datasource.username=root
   spring.datasource.password=YOUR_MYSQL_PASSWORD
   ```

### 4. Start the Application
- **Windows (PowerShell):**
  ```powershell
  .\mvnw.cmd clean spring-boot:run
  ```
- **macOS / Linux:**
  ```bash
  ./mvnw clean spring-boot:run
  ```

On first startup, `DataSeeder` automatically populates sample policies, bank accounts, payout requests, and transactions.

### 5. Access the Application
Open your browser and navigate to:
```text
http://localhost:8081/etiqaplus/demo-login
```

---

## Seeded Demo Accounts

| Code | Persona | Wallet Status | Initial Balance | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `CUST001` | Aiman Hakim | `ACTIVE` | RM 2,500.00 | Happy-path testing across UC003, UC004, UC005, UC01, and UC02 |
| `CUST002` | Siti Nurhaliza | `ACTIVE` | RM 5.00 | Tests RM 10.00 minimum balance enforcement (UC003 & UC004 E2) |
| `CUST003` | Jason Tan | `SUSPENDED` | RM 800.00 | Tests suspended-wallet access restriction & popup alert (UC004 E1) |

---

## Running Automated Tests
Run the JUnit 5 + MockMvc integration test suite (all database writes roll back automatically via `@Transactional`):

```powershell
.\mvnw.cmd test
```

---

## Security & Git Hygiene Checklist (For Contributors)
Before committing changes to Git:
1. Confirm `.gitignore` includes:
   ```gitignore
   src/main/resources/application.properties
   uploads/
   ```
2. Keep `src/main/resources/application.properties.example` updated with placeholder values only (no real passwords).
3. If `application.properties` was previously tracked by Git, untrack it without deleting your local copy:
   ```powershell
   git rm --cached src/main/resources/application.properties
   ```
# Coupon Service

A production-grade, cloud-native coupon issuance and redemption microservice built with **Java 21**, **Spring Boot 3**, and **PostgreSQL (Neon)**, deployed to **Google Cloud Run** via keyless **GitHub Actions CI/CD**.

Designed to handle real-world distributed systems challenges—including **concurrent redemption race conditions**, **idempotent retries**, and **cryptographic tamper protection**—with an embedded, mobile-responsive web UI and QR code generator for live testing.

---

## Live Demo

* **Web UI & API Base URL:** __APP_URL__

---

## Architecture

```mermaid
flowchart LR
    Client["Web UI / API Client"] -->|HTTPS| CR["Google Cloud Run\n(Spring Boot 3 / Java 21)"]
    CR -->|JPA + Flyway| DB["Neon Serverless\nPostgreSQL"]
    SM["GCP Secret Manager\n(DB Creds & HMAC Key)"] -.->|Runtime Injection| CR
    GH["GitHub Actions\n(Testcontainers CI)"] -->|Keyless OIDC / WIF| AR["Artifact Registry\n(Docker Image)"]
    AR -->|Deploy| CR
LayerTechnologyPurposeBackendJava 21, Spring Boot 3, Spring Data JPAREST API, validation, optimistic locking, static UI hostingDatabaseNeon Serverless PostgreSQL, FlywayACID-compliant persistence & versioned schema migrationsSecurityHMAC-SHA256, GCP Secret ManagerSigned redemption tokens & zero-hardcoded-secrets runtimeTestingJUnit 5, Testcontainers (PostgreSQL), k6Integration tests, concurrency suites, and live load benchmarksCI/CD & HostingGitHub Actions, WIF (OIDC), Docker, Cloud RunAutomated test-build-deploy pipeline with scale-to-zero hostingCore Engineering Guarantees1. Concurrency Control (Optimistic Locking)Under high-concurrency scenarios (e.g., multiple staff members scanning the same single-use coupon simultaneously), naive read-modify-write logic causes double-redemption.Coupon entities are guarded with JPA Optimistic Locking (@Version).Concurrent updates trigger an OptimisticLockingFailureException, which the controller maps to HTTP 409 Conflict, prompting a safe client retry without corrupting remainingUses.2. Idempotent RedemptionsNetwork timeouts often cause clients to retry POST requests.Every redemption requires an Idempotency-Key header.Duplicate requests carrying the same key return the original outcome safely without double-decrementing the coupon's remaining uses.3. Cryptographic Integrity (HMAC-SHA256)To prevent attackers from guessing UUIDs or forging redemption links:Every created coupon is signed using HMAC-SHA256 with a secret key injected from GCP Secret Manager (APP_HMAC_SECRET).The redemption endpoint validates the sig query parameter in constant time before modifying state; missing or tampered signatures are rejected with HTTP 403 Forbidden.Each coupon response includes a ready-to-scan QR code URL encoding the signed redemption path, rendered directly in the embedded UI.Load & Concurrency Benchmarks (k6)Tested against the live Google Cloud Run deployment (us-east1, 512Mi, max-instances=3) backed by Neon Serverless PostgreSQL using load-tests/coupon-load-test.js.ScenarioWorkloadResult100-VU Race Condition100 concurrent VUs redeeming the same 1-use coupon1 200 OK • 9 409 Conflict (Optimistic Lock) • 90 400 Bad Request • 0 double-redemptions / 5xxSustained Create + Redeem20 VUs over 35s (2,182 HTTP requests)0.00% error rate • 141ms median • 241ms p95 • 324ms p99API ReferenceCreate CouponPOST /api/v1/couponsRequest Body{
  "serviceType": "Pilates Class",
  "discountAmount": "20% OFF",
  "expirationDate": "2027-01-28",
  "recipientName": "Jane Doe",
  "recipientEmail": "jane@example.com",
  "usesAllowed": 3
}
serviceType, discountAmount, and expirationDate (@FutureOrPresent) are required.usesAllowed accepts 1–10 (omit or pass null for unlimited uses).Response (201 Created){
  "id": "3ac648ac-75ca-4ddf-a677-9a5eb0de80a5",
  "serviceType": "Pilates Class",
  "discountAmount": "20% OFF",
  "expirationDate": "2027-01-28",
  "usesAllowed": 3,
  "remainingUses": 3,
  "redemptionCount": 0,
  "status": "ACTIVE",
  "signature": "BW8HqDdQzQsrm-Lk0OmC4ea_m5gccsnPmqI5oELHKSg",
  "qrCodeUrl": "[https://api.qrserver.com/v1/create-qr-code/?size=280x280&data=](https://api.qrserver.com/v1/create-qr-code/?size=280x280&data=)..."
}
Redeem CouponPOST /api/v1/coupons/{id}/redeem?sig={signature}HeadersHeaderRequiredDescriptionIdempotency-KeyYesUnique UUID per redemption attemptX-Staff-IdNoActor identifier for audit logging (defaults to owner)Status Codes200 OK — Coupon redeemed successfully (or idempotent replay).400 Bad Request — Coupon expired, exhausted, or invalid state.403 Forbidden — Invalid or tampered HMAC-SHA256 signature.409 Conflict — Concurrent redemption detected via optimistic locking.CI/CD & Cloud DeploymentEvery push to main triggers .github/workflows/deploy.yml:Automated Testing: Runs mvn clean test with Testcontainers spinning up an ephemeral PostgreSQL container to verify Flyway migrations, HMAC validation, idempotency, and concurrent redemption behavior.Keyless GCP Authentication: Authenticates via Workload Identity Federation (OIDC)—eliminating long-lived JSON service account keys.Container Build & Push: Builds a minimal production Docker image and pushes it to Google Artifact Registry.Cloud Run Deployment: Deploys with --min-instances=0, --max-instances=3, 512Mi memory, and runtime secret injection from GCP Secret Manager (SPRING_DATASOURCE_URL, DB_USERNAME, DB_PASSWORD, APP_HMAC_SECRET).Local DevelopmentPrerequisitesJava 21Maven 3.9+Docker (for Testcontainers)k6 (optional, for load testing)Run Tests (Integration & Concurrency Suite)Bashmvn clean test
Run LocallyBashexport SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/coupons"
export DB_USERNAME="postgres"
export DB_PASSWORD="your-password"
export APP_HMAC_SECRET="local-dev-secret"

mvn spring-boot:run
Open http://localhost:8080 to access the embedded Create & Redeem web UI.Run k6 Load & Concurrency TestsBashBASE_URL=__APP_URL__ k6 run load-tests/coupon-load-test.js

# Banking Ledger System - Run Instructions

## Prerequisites

### 1. Install Maven
```bash
# On Ubuntu/Debian
sudo apt-get update
sudo apt-get install -y maven

# On macOS with Homebrew
brew install maven

# Verify installation
mvn --version
```

### 2. Install Java 17 (OpenJDK)
```bash
# On Ubuntu/Debian
sudo apt-get install -y openjdk-17-jdk

# On macOS with Homebrew
brew install openjdk@17

# Set JAVA_HOME (if needed)
export JAVA_HOME=$(/usr/libexec/java_home -v 17)

# Verify installation
java -version
```

### 3. Install PostgreSQL
```bash
# On Ubuntu/Debian
sudo apt-get install -y postgresql postgresql-contrib

# Start PostgreSQL service
sudo service postgresql start

# Create the database and user
sudo -u postgres psql -c "CREATE USER banking_user WITH PASSWORD 'banking_pass';"
sudo -u postgres psql -c "CREATE DATABASE banking OWNER banking_user;"
```

### 4. Install Keycloak
```bash
# Download and extract Keycloak
wget https://downloads.keycloak.org/23.0.4/keycloak-23.0.4.tar.gz
tar -xzf keycloak-23.0.4.tar.gz

# Start Keycloak server
cd keycloak-23.0.4
./bin/keycloak.sh start

# Or use Docker
docker run -p 8080:8080 -e KEYCLOAK_ADMIN=admin -e KEYCLOAK_PASSWORD=admin \
  quay.io/keycloak/keycloak:23.0.4 start-dev
```

### 5. Install Kafka
```bash
# On Ubuntu/Debian
sudo apt-get install -y kafka

# Start Kafka and Zookeeper
sudo systemctl start kafka
sudo systemctl enable kafka

# Or use Docker Compose
# Create docker-compose.yml
version: '3'
services:
  zookeeper:
    image: bitnami/zookeeper:latest
    ports: - "2181:2181"
    environment:
      - ALLOW_ANONYMOUS_LOGIN=yes

  kafka:
    image: bitnami/kafka:latest
    ports:
      - "9092:9092"
    depends_on:
      - zookeeper
    environment:
      - KAFKA_BROKER_ID=1
      - KAFKA_ZOOKEEPER_CONNECT=localhost:2181
      - KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://localhost:9092
      - KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1
```

## Configuration

### Update application.yml

Ensure the following settings match your environment:

```yaml
# src/main/resources/application.yml

server:
  port: 8080

spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/banking
    username: banking_user
    password: banking_pass
    hikari:
      maximum-pool-size: 10

  jpa:
    hibernate:
      ddl-auto: none
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    baseline-on-migrate: true
    baseline-version: "0"
    locations: classpath:db/migration

  kafka:
    bootstrap-servers: localhost:9092
    consumer:
      group-id: banking-ledger-group
      auto-offset-reset: earliest
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.apache.kafka.common.serialization.StringSerializer

keycloak:
  auth-server-url: http://localhost:8080/realms/banking
  realm: banking
  resource: banking-ledger
  enable-basic-auth: true
  use-resource-role-mappings: true

springdoc:
  api-docs:
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
```

## Running the Project

### 1. Start Dependencies First

```bash
# Start PostgreSQL
sudo service postgresql start

# Start Keycloak (in separate terminal)
cd keycloak-23.0.4
./bin/keycloak.sh start

# Start Kafka (in separate terminal)
# If using Docker Compose: docker-compose up -d
```

### 2. Create Keycloak Realm

Access Keycloak at `http://localhost:8080`:
- Login: admin/admin
- Create realm: "banking"
- Create client: "banking-ledger" (type: bearer-only, root URL: http://localhost:8080)
- Create user: "banking-user" with password "banking-password"
- Assign role: "admin" to the user

### 3. Build and Run the Application

```bash
# From the project directory
cd /mnt/c/Users/sawan/OneDrive/Documents/DBCP/banking-ledger

# Build the project
mvn clean compile

# Run the application
mvn spring-boot:run
```

### 4. Access the Application

```
API:              http://localhost:8080
Swagger UI:       http://localhost:8080/swagger-ui.html
API Documentation: http://localhost:8080/v3/api-docs
```

## Testing the Application

### Using curl

```bash
# 1. Get authentication token from Keycloak
TOKEN=$(curl -s -X POST "http://localhost:8080/realms/banking/protocol/openid-connect/token" \
  -d "client_id=banking-ledger" \
  -d "username=banking-user" \
  -d "password=banking-password" \
  -d "grant_type=password" | jq -r .access_token)

# 2. Create a customer
curl -X POST "http://localhost:8080/api/customers" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"firstName": "Alice", "lastName": "Smith", "email": "alice@example.com"}'

# 3. Create another customer (Bob)
curl -X POST "http://localhost:8080/api/customers" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"firstName": "Bob", "lastName": "Johnson", "email": "bob@example.com"}'

# 4. Get customer IDs and create accounts (automatically done via cascading)

# 5. Transfer money from Alice to Bob
# First get account IDs
curl -X GET "http://localhost:8080/api/customers/1" \
  -H "Authorization: Bearer $TOKEN"

# Then transfer (replace ACCOUNT_FROM and ACCOUNT_TO with actual IDs)
curl -X POST "http://localhost:8080/api/transfers?fromAccountId=1&toAccountId=2&amount=100&idempotencyKey=test-001" \
  -H "Authorization: Bearer $TOKEN"
```

### Using Swagger UI

Visit `http://localhost:8080/swagger-ui.html` to see all available endpoints and test them interactively.

## Running Tests

```bash
# Run all tests
mvn test

# Specific test classes
mvn test -Dtest=TransferServiceTest
mvn test -Dtest=KYCServiceTest
```

## Project Structure Summary

```
banking-ledger/
├── pom.xml                                          # Maven build configuration
├── src/main/java/com/banking/
│   ├── BankingLedgerApplication.java               # Main Spring Boot application
│   ├── config/                                      # KeycloakConfig, KafkaConfig
│   ├── controller/                                  # REST controllers
│   ├── model/                                       # JPA entities
│   ├── model/enums/                                 # AccountType, EntryType, KYCStatus, TransactionStatus
│   ├── repository/                                  # Spring Data JPA repositories
│   ├── service/                                     # Business logic services
│   ├── dto/                                         # Data transfer objects
│   └── kafka/                                       # Kafka configuration
├── src/main/resources/
│   ├── application.yml                              # Spring/Flyway/Kafka config
│   └── db/migration/V1__Initial_Schema.sql          # Database migration
├── src/test/java/com/banking/
│   ├── TransferServiceTest.java                     # 7 test methods
│   └── KYCServiceTest.java                          # 6 test methods
└── RUN_INSTRUCTIONS.md                              # This file
```

## Project Features

### Implemented

✅ Double-entry bookkeeping (every transfer = 1 DEBIT + 1 CREDIT summing to zero)  
✅ Atomic transfers with database transactions  
✅ Idempotency keys (prevents double-charging on retry)  
✅ Sufficient balance validation  
✅ Keycloak OAuth2 security with role-based access  
✅ KYC workflow (PENDING → APPROVED/REJECTED)  
✅ Kafka event publishing (transfer-completed, kyc-status-changed)  
✅ Concurrency safety (SELECT FOR UPDATE pattern)  
✅ OpenAPI documentation (Swagger UI)  
✅ Comprehensive test coverage (13 test methods)  
✅ Flyway database migration management  

### Test Commands

```bash
# Run all tests
mvn test

# Run transfer tests
mvn test -Dtest=TransferServiceTest

# Run KYC tests
mvn test -Dtest=KYCServiceTest
```

## Expected Test Output

```
-------------------------------------------------------
 T E S T S
-------------------------------------------------------
Running com.banking.service.TransferServiceTest
Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.234 sec

Running com.banking.service.KYCServiceTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.987 sec

Results:
  Tests run: 13, Failures: 0, Errors: 0, Skipped: 0
```

## Troubleshooting

### Common Issues

1. **Connection refused (PostgreSQL)**
   - Ensure PostgreSQL is running: `sudo service postgresql start`
   - Check connection: `psql -U banking_user -d banking -h localhost`

2. **Keycloak authentication failed**
   - Verify Keycloak is running at http://localhost:8080
   - Check realm name, client ID, and credentials in application.yml
   - Ensure you're using the correct authentication token

3. **Kafka connection failed**
   - Ensure Kafka is running on localhost:9092
   - Check Docker Compose status if using Docker
   - Verify bootstrap-servers setting in application.yml

4. **Flyway migration failed**
   - Ensure database user has permissions
   - Check application.yml datasource configuration
   - Verify V1__Initial_Schema.sql is in correct location

5. **Application won't start**
   - Check Java version (requires Java 17+)
   - Verify all dependencies in pom.xml are compatible
   - Check console output for specific error messages
```

## Project Deliverables

### Submission Requirements

1. **Working Demo** - Application running at http://localhost:8080
2. **GitHub Repository** - With clean commits, README, and setup instructions
3. **Architecture Diagram** - Data flow and API documentation
4. **Test Results** - All 13 tests passing
5. **10-Minute Presentation** - Covering problem, design, challenges, results, next steps
6. **Individual Reflections** - What was learned and what was owned

### Evaluation Criteria

- ✅ Working demo (deployed or screen-recorded)
- ✅ GitHub repository with clean commits, README, and setup instructions
- ✅ Architecture diagram and data/API documentation
- ✅ Test results with performance/accuracy numbers
- ✅ 10-minute final presentation
- ✅ Individual reflection from each team member

## Development Phases Overview

### Phase 1: Foundation (Weeks 1-2)
- Project setup, PostgreSQL configuration
- Flyway migration V1__Initial_Schema.sql
- Customer and Account entity models

### Phase 2: Core Banking (Weeks 3-4)
- TransferService with double-entry bookkeeping
- Idempotency key implementation
- Atomic transaction management

### Phase 3: Security (Weeks 5-6)
- Keycloak OAuth2 integration
- Role-based access control
- Secure API endpoints

### Phase 4: Event-Driven (Weeks 7-8)
- Kafka producer configuration
- Transfer event publishing
- KYC status event publishing

### Phase 5: KYC & Fraud (Weeks 9-10)
- KYCApplication state machine
- KYC submit/review/reject APIs
- Fraud rules (limits, velocity checks)

### Phase 6: Testing & Polish (Weeks 11-12)
- Concurrency tests
- OpenAPI documentation generation
- Monthly statements API
- Bug fixes and refinements

### Phase 7: Presentation (Week 13)
- Working demo preparation
- 10-minute presentation deck
- Individual reflections documentation
- GitHub repository finalization
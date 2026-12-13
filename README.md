# CarePulse Health — Hospital Management System (HMS)

A full-stack **Hospital Management System** built with **Java, Spring Boot 3, Spring Security 6, Spring Data JPA, MySQL 8, Thymeleaf, Bootstrap 5, and Vanilla JavaScript**.

Designed with a clean 4-layer MVC architecture, role-based access control (**Admin**, **Doctor**, **Patient**), real-time slot conflict prevention, electronic medical records, itemized hospital billing, and printable prescriptions & invoices.

---

## Table of Contents
1. [Project Overview](#project-overview)
2. [Features List](#features-list)
3. [Technology Stack](#technology-stack)
4. [System Architecture](#system-architecture)
5. [Folder Structure](#folder-structure)
6. [Database ER Diagram](#database-er-diagram)
7. [UML Diagrams (Use Case, Class, Sequence)](#uml-diagrams)
8. [Installation & MySQL Configuration](#installation--mysql-configuration)
9. [Running the Application](#running-the-application)
10. [Demo Accounts](#demo-accounts)
11. [Screenshots](#screenshots)
12. [Testing Documentation](#testing-documentation)
13. [Project Limitations](#project-limitations)
14. [Future Enhancements](#future-enhancements)

---

## Project Overview

**CarePulse Health** digitizes end-to-end hospital clinic operations across three user roles:
- **Patients** can self-register, browse departments and doctors, book conflict-free appointments, track visit status, view/print prescriptions, and monitor itemized invoices.
- **Doctors** manage their consultation queue, view today's schedule and authorized patient profiles, record clinical diagnoses/prescriptions, and update availability.
- **Administrators** oversee live hospital metrics, manage departments, doctors, patients, and appointments, add itemized billing charges, and record simulated demo payments.

---

## Features List

### Public Portal
- Responsive hospital landing page (`/`), About Hospital page (`/about`), searchable Department Directory (`/departments`), and filterable Doctor Directory (`/doctors`)
- Patient self-registration (`/register`) with Jakarta Bean Validation and BCrypt password hashing
- Unified role-routed Login (`/login`) with disabled-account & session-expiry notices

### Admin Module (`/admin/**`)
- Live database dashboard: Total Patients, Total Doctors, Total Appointments, Today's Appointments, Collected Revenue, Pending Bills, and Appointment Status Overview bars
- Full **Department CRUD**, **Doctor CRUD** (with enable/disable toggle), and **Patient CRUD**
- Server-side search, multi-filter (`status`, `date`, `department`), pagination, and deletion guards
- **Itemized Billing** (`/admin/bills/{id}`): add/remove `BillItem` charges, automatic total recalculation, demo payment settlement (`CASH`, `CARD`, `UPI`, `BANK_TRANSFER`), bill cancellation, and printable invoices

### Doctor Module (`/doctor/**`)
- Clinical dashboard with Today's Schedule and status counters (`PENDING`, `CONFIRMED`, `COMPLETED`)
- Server-side searchable & paginated appointment queue (`/doctor/appointments`)
- Authorized patient clinical profile & visit history (`/doctor/patients/{id}`) — blocked (`403`) for unassigned patients
- Consultation & Prescription editor (`/doctor/appointments/{id}/record`) — completing a visit saves a `MedicalRecord` and auto-generates a `PENDING` `Bill`
- Consultation history (`/doctor/history`), printable prescriptions, and schedule/profile editor

### Patient Module (`/patient/**`)
- Patient portal dashboard with quick directory links and appointment KPIs
- Interactive appointment booking (`/patient/appointments/book`) with dynamic `fetch()` department→doctor loading, booked-slot disabling (`/api/doctors/{id}/booked-slots`), and live summary card
- Server-side conflict guards preventing past dates, doctor double-bookings, and overlapping patient bookings
- Appointment history with status tracking & permitted cancellation (`PENDING`/`CONFIRMED` only)
- Private medical records & printable prescriptions (`/patient/records`), plus billing history summary & printable invoices (`/patient/bills`)

---

## Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Language & Runtime** | Java (targets Java 17 bytecode; verified on OpenJDK 27) |
| **Backend Framework** | Spring Boot 3.3.5, Spring MVC, Spring Security 6, Spring Validation |
| **ORM & Database** | Spring Data JPA, Hibernate 6.5, MySQL 8 (plus optional H2 `dev` profile) |
| **Frontend** | Thymeleaf, HTML5, CSS3, Bootstrap 5.3, Bootstrap Icons, Vanilla ES6+ JS |
| **Build & Testing** | Apache Maven Wrapper (`mvnw.cmd`), JUnit 5, Mockito, Spring MockMvc |

---

## System Architecture

```mermaid
flowchart TD
    UI["Browser UI (Thymeleaf + Bootstrap 5 + Vanilla JS)"]
    SEC["Spring Security 6 FilterChain (BCrypt + RBAC + CSRF + Session)"]
    CTRL["Presentation Layer (@Controller & @RestController + DTO Validation)"]
    SVC["Service Layer (@Service + @Transactional Business & Ownership Rules)"]
    REPO["Data Access Layer (Spring Data JPA + @EntityGraph / JOIN FETCH)"]
    DB["MySQL 8 Database (hms_db)"]

    UI -->|"HTTP GET / POST + CSRF"| SEC
    SEC -->|"Authorized Request"| CTRL
    CTRL -->|"Validated DTOs"| SVC
    SVC -->|"Entity Operations"| REPO
    REPO -->|"Hibernate SQL"| DB
    DB -->|"Result Rows"| REPO
    REPO --> SVC
    SVC --> CTRL
    CTRL -->|"Model + Thymeleaf View / JSON"| UI
```

---

## Folder Structure

```text
hospital-management-system/
├── pom.xml                                  # Maven dependencies & JDK build configuration
├── mvnw.cmd                                 # Maven Wrapper (runs Maven without global install)
├── database/
│   └── schema.sql                           # MySQL 8 normalized DDL (9 tables, FKs, indexes)
└── src/
    ├── main/
    │   ├── java/com/hms/
    │   │   ├── HmsApplication.java          # Spring Boot entry point
    │   │   ├── config/                      # SecurityConfig, CustomUserDetailsService, DataInitializer
    │   │   ├── controller/                  # Home, Auth, Admin, Doctor, Patient, ApiLookup controllers
    │   │   ├── dto/                         # Validated form & request DTOs
    │   │   ├── entity/                      # 9 JPA entities (User..Payment, BillItem)
    │   │   ├── enums/                       # Role, Gender, AppointmentStatus, PaymentStatus, PaymentMethod, TransactionStatus
    │   │   ├── exception/                   # GlobalExceptionHandler & custom exceptions
    │   │   ├── repository/                  # 9 Spring Data JPA repositories
    │   │   └── service/                     # Business logic, conflict checks & ownership guards
    │   └── resources/
    │       ├── application.properties       # Default MySQL configuration (env-var overridable)
    │       ├── application-dev.properties   # Optional H2 in-memory preview profile
    │       ├── static/css/style.css         # Custom blue & teal healthcare theme + print styles
    │       ├── static/js/app.js             # Slot lookup, dynamic dropdowns, search & toggles
    │       └── templates/                   # Thymeleaf views (public, auth, admin, doctor, patient, shared, error)
    └── test/java/com/hms/                   # Unit, @DataJpaTest, Security, Module & E2E tests (43 tests)
```

---

## Database ER Diagram

```mermaid
erDiagram
    USERS ||--o| DOCTORS : "1:1 account"
    USERS ||--o| PATIENTS : "1:1 account"
    DEPARTMENTS ||--o{ DOCTORS : "1:N assigned"
    PATIENTS ||--o{ APPOINTMENTS : "1:N books"
    DOCTORS ||--o{ APPOINTMENTS : "1:N attends"
    APPOINTMENTS ||--o| MEDICAL_RECORDS : "1:1 clinical note"
    APPOINTMENTS ||--o| BILLS : "1:1 generates"
    BILLS ||--o{ BILL_ITEMS : "1:N line items"
    BILLS ||--o{ PAYMENTS : "1:N transactions"

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password
        varchar phone
        varchar role
        boolean enabled
        datetime created_at
    }
    DEPARTMENTS {
        bigint id PK
        varchar name UK
        varchar description
        datetime created_at
    }
    DOCTORS {
        bigint id PK
        bigint user_id FK
        bigint department_id FK
        varchar specialization
        varchar qualification
        int experience_years
        decimal consultation_fee
        varchar available_days
        varchar available_time_slot
    }
    PATIENTS {
        bigint id PK
        bigint user_id FK
        date date_of_birth
        varchar gender
        varchar blood_group
        varchar address
        varchar emergency_contact
    }
    APPOINTMENTS {
        bigint id PK
        bigint patient_id FK
        bigint doctor_id FK
        date appointment_date
        time appointment_time
        varchar status
        varchar reason
        datetime created_at
    }
    MEDICAL_RECORDS {
        bigint id PK
        bigint appointment_id FK
        text diagnosis
        text prescription
        text doctor_notes
        datetime recorded_at
    }
    BILLS {
        bigint id PK
        bigint appointment_id FK
        decimal consultation_fee
        decimal medicine_charges
        decimal other_charges
        decimal total_amount
        varchar payment_status
        datetime generated_at
        datetime paid_at
    }
    BILL_ITEMS {
        bigint id PK
        bigint bill_id FK
        varchar description
        int quantity
        decimal unit_price
        decimal line_total
    }
    PAYMENTS {
        bigint id PK
        bigint bill_id FK
        decimal amount
        varchar payment_method
        varchar transaction_reference UK
        varchar status
        varchar remarks
        datetime paid_at
    }
```

---

## UML Diagrams

### 1. Use Case Diagram

```mermaid
flowchart LR
    Guest["Visitor / Unauthenticated"]
    Patient["Patient"]
    Doctor["Doctor"]
    Admin["Administrator"]

    subgraph HMS["CarePulse Hospital Management System"]
        UC1["Browse Departments & Doctors"]
        UC2["Register Patient Account"]
        UC3["Sign In / Sign Out"]
        UC4["Book & Cancel Appointment"]
        UC5["View Prescriptions & Invoices"]
        UC6["Confirm / Cancel Assigned Visits"]
        UC7["Record Diagnosis & Prescription"]
        UC8["View Assigned Patient History"]
        UC9["Manage Departments, Doctors & Patients"]
        UC10["Manage Appointments, Bill Items & Payments"]
    end

    Guest --> UC1
    Guest --> UC2
    Guest --> UC3
    Patient --> UC1
    Patient --> UC3
    Patient --> UC4
    Patient --> UC5
    Doctor --> UC3
    Doctor --> UC6
    Doctor --> UC7
    Doctor --> UC8
    Admin --> UC3
    Admin --> UC9
    Admin --> UC10
```

### 2. Core Domain Class Diagram

```mermaid
classDiagram
    class User {
        -Long id
        -String fullName
        -String email
        -String password
        -Role role
        -boolean enabled
    }
    class Department {
        -Long id
        -String name
        -String description
    }
    class Doctor {
        -Long id
        -String specialization
        -String qualification
        -BigDecimal consultationFee
        -String availableDays
    }
    class Patient {
        -Long id
        -LocalDate dateOfBirth
        -Gender gender
        -String bloodGroup
    }
    class Appointment {
        -Long id
        -LocalDate appointmentDate
        -LocalTime appointmentTime
        -AppointmentStatus status
        -String reason
    }
    class MedicalRecord {
        -Long id
        -String diagnosis
        -String prescription
        -String doctorNotes
    }
    class Bill {
        -Long id
        -BigDecimal consultationFee
        -BigDecimal totalAmount
        -PaymentStatus paymentStatus
        +recalculateTotal()
    }
    class BillItem {
        -Long id
        -String description
        -int quantity
        -BigDecimal unitPrice
        -BigDecimal lineTotal
    }
    class Payment {
        -Long id
        -BigDecimal amount
        -PaymentMethod paymentMethod
        -String transactionReference
        -TransactionStatus status
    }

    User "1" -- "0..1" Doctor
    User "1" -- "0..1" Patient
    Department "1" -- "0..*" Doctor
    Patient "1" -- "0..*" Appointment
    Doctor "1" -- "0..*" Appointment
    Appointment "1" -- "0..1" MedicalRecord
    Appointment "1" -- "0..1" Bill
    Bill "1" -- "0..*" BillItem
    Bill "1" -- "0..*" Payment
```

### 3. Appointment-to-Billing Sequence Diagram

```mermaid
sequenceDiagram
    actor P as Patient
    actor A as Admin
    actor D as Doctor
    participant App as Spring Boot MVC & Services
    participant DB as MySQL (hms_db)

    P->>App: POST /patient/appointments/book
    App->>DB: Check doctor & patient slot availability
    DB-->>App: Slot available
    App->>DB: INSERT appointments (PENDING)
    App-->>P: Redirect + Booking Confirmed (PENDING)

    A->>App: POST /admin/appointments/{id}/status (CONFIRMED)
    App->>DB: UPDATE appointments SET status='CONFIRMED'

    D->>App: POST /doctor/appointments/{id}/record (Diagnosis + Rx)
    App->>DB: UPDATE appointments SET status='COMPLETED'
    App->>DB: INSERT medical_records
    App->>DB: INSERT bills (status='PENDING')

    A->>App: POST /admin/bills/{id}/items (Add Lab/Medicine Item)
    App->>DB: INSERT bill_items & UPDATE bills.total_amount

    A->>App: POST /admin/bills/{id}/pay (Demo Payment)
    App->>DB: UPDATE bills SET payment_status='PAID' & INSERT payments
    P->>App: GET /patient/bills/{id}/invoice
    App-->>P: Render Printable Paid Invoice
```

---

## Installation & MySQL Configuration

### Prerequisites
- **Java JDK 17+**
- **MySQL 8.0+** (or use the `dev` H2 profile for instant local preview without MySQL)
- **Git**

### 1. Clone the Repository
```bash
git clone https://github.com/<your-username>/hospital-management-system.git
cd hospital-management-system
```

### 2. Configure MySQL
1. Start your local MySQL 8 server on port `3306`.
2. *(Optional)* Run `database/schema.sql` in MySQL Workbench or CLI if you want to pre-create the schema manually; otherwise Hibernate automatically creates `hms_db` and its tables on startup.
3. Set your database credentials via environment variables (recommended) or update `src/main/resources/application.properties`:
   ```powershell
   $env:DB_USERNAME="your_mysql_user"
   $env:DB_PASSWORD="your_mysql_password"
   ```

---

## Running the Application

### Option A: With MySQL (Default)
```powershell
.\mvnw.cmd spring-boot:run
```

### Option B: Quick Local Preview Without MySQL (`dev` H2 Profile)
```powershell
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
```

Once started, open **`http://localhost:8080`** (health check endpoint: `http://localhost:8080/test`).

---

## Demo Accounts

When the database is empty on first startup, `DataInitializer` automatically seeds synthetic demo records (no real patient data is used):

| Role | Demo Email | Demo Password | Portal URL |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin@hms.com` | `admin123` | `/admin/dashboard` |
| **Doctor** | `dr.sharma@hms.com` | `doctor123` | `/doctor/dashboard` |
| **Patient** | `patient@hms.com` | `patient123` | `/patient/dashboard` |

> **Security Note:** These credentials are strictly for local portfolio/demo evaluation. Change or disable `DataInitializer` before deploying to any public environment.

---

## Screenshots

Add screenshots to `docs/screenshots/` and link them here before publishing:

| Screen | Description | Preview |
| :--- | :--- | :--- |
| **Public Landing** | Hero overview, departments, and specialist cards | `docs/screenshots/landing.png` |
| **Appointment Booking** | Department→Doctor fetch, slot chips, live summary | `docs/screenshots/booking.png` |
| **Admin Dashboard** | Live DB KPIs and appointment status distribution | `docs/screenshots/admin-dashboard.png` |
| **Doctor Consultation** | Clinical diagnosis, prescription & history view | `docs/screenshots/doctor-rx.png` |
| **Printable Invoice** | Itemized `BillItem` table and payment receipt | `docs/screenshots/invoice.png` |

---

## Testing Documentation

Run the full automated test suite (43 tests across 10 test classes) using the Maven Wrapper:

```powershell
.\mvnw.cmd test
```

| Test Class | Type | Focus |
| :--- | :--- | :--- |
| `BillTest` | Unit (JUnit 5) | Bill & `BillItem` total calculation |
| `AppointmentServiceTest` | Unit (Mockito) | Double-booking guards, ownership, Rx & bill generation |
| `HospitalRepositoryTest` | `@DataJpaTest` | All 8 JPA repositories, unique constraints, Bean Validation |
| `SecurityAndAuthIntegrationTest` | MockMvc (`@SpringBootTest`) | BCrypt registration, role logins, RBAC `403`, horizontal isolation, CSRF logout |
| `AdminModuleIntegrationTest` | MockMvc (`@SpringBootTest`) | Dashboard metrics, Department/Patient/Doctor CRUD, pagination, billing |
| `DoctorModuleIntegrationTest` | MockMvc (`@SpringBootTest`) | Today's queue, filters, Rx save, assigned patient privacy (`403`) |
| `PatientModuleIntegrationTest` | MockMvc (`@SpringBootTest`) | Booking validations, cancellations, records, financial summary |
| `BillingAndMedicalRecordsIntegrationTest` | MockMvc (`@SpringBootTest`) | Add/remove `BillItem`, demo settlement, `CANCELLED` guards |
| `AppointmentLifecycleE2ETest` | End-to-End MockMvc | Multi-role login → booking → conflict block → confirm → consult → invoice → paid |
| `QaEdgeCasesIntegrationTest` | MockMvc (`@SpringBootTest`) | 404/400 error handling, case-insensitive login, disabled doctor guard |

---

## Project Limitations

- **Simulated Billing Only:** Payments are recorded locally (`PaymentMethod` demo settlement) with no live payment gateway (Stripe/Razorpay) integration.
- **No Automated Email/SMS Reminders:** Appointment confirmations and cancellations update portal status without external SMTP/SMS dispatch.
- **Monolithic Architecture:** Built intentionally as a clean server-rendered Spring Boot MVC monolith rather than distributed microservices.

---

## Future Enhancements

- Integrate **email/SMS notifications** (Spring Mail / Twilio) for booking confirmations and reminders.
- Add **PDF export** (OpenPDF / iText) for prescriptions and invoices alongside browser print.
- Support **multi-shift doctor calendars** and custom slot durations per specialty.
- Add **audit logging** and **2FA / password reset** via email token.

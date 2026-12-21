# MotorSure – AI-Powered Motor Insurance Management System

MotorSure is a full-stack motor insurance management platform designed to simplify insurance operations, streamline claim workflows, and assist claim adjusters with AI-powered vehicle damage assessment.

The platform provides separate portals for policyholders, claim adjusters, and administrators, covering the insurance journey from vehicle registration and policy purchase to claim assessment, settlement, and closure.

## 🚀 Key Features

### 👤 Policyholder Portal
- User registration and JWT-based authentication.
- Vehicle registration and management.
- Insurance premium calculation and quote generation.
- Policy purchase and policy issuance.
- Claim reporting (First Notice of Loss – FNOL).
- Claim tracking with status timelines.
- Upload and download claim evidence.

### 🛠️ Adjuster Portal
- View and manage assigned claims.
- Review claim details and supporting evidence.
- AI-powered vehicle damage assessment.
- Manage investigation activities and tasks.
- Approve or reject claims with documented reasons.
- Calculate settlements and process simulated payouts.
- Close completed claims.

### 🛡️ Admin Portal
- Operational dashboard for claim monitoring.
- Monitor unassigned and administrator-assigned claims.
- Assign claims to available adjusters.
- View claim distribution and operational information.

### 🤖 AI-Powered Damage Assessment
- Integrates a Python FastAPI service with a hosted Roboflow computer vision workflow.
- Analyzes uploaded vehicle damage images.
- Identifies damage categories such as dents, scratches, and bumper damage.
- Generates damage severity estimates and confidence information.
- Stores assessment results for adjuster review.

**Note:** AI assessments are advisory. Final claim decisions remain under human adjuster control.

## 🧰 Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React, Vite, JavaScript, Tailwind CSS |
| API Communication | Axios, REST APIs |
| Backend | Java 21, Spring Boot |
| Security | Spring Security, JWT, BCrypt |
| ORM | Spring Data JPA, Hibernate |
| Database | MySQL |
| AI Service | Python, FastAPI, Roboflow |
| Testing | JUnit, Mockito, Postman |
| Build Tools | Maven, npm |
| Version Control | Git, GitHub |

## 🏗️ System Architecture

MotorSure follows a layered client-server architecture with a separate AI service for vehicle damage analysis.

```text
             POLICYHOLDER / ADJUSTER / ADMIN
                           |
                           v
                   REACT FRONTEND
                     (Port 5173)
                           |
                           v
                   AXIOS API CLIENT
                  JWT Authentication
                           |
                      HTTP / REST
                           |
                           v
                   SPRING BOOT API
                     (Port 8080)
                           |
              +------------+------------+
              |            |            |
              v            v            v
         Controller     Service      Security
              |            |
              |            v
              |        Repository
              |            |
              |            v
              |        HIBERNATE
              |            |
              |            v
              |         MYSQL DB
              |
              +------> AI Integration
                            |
                            v
                      FASTAPI SERVICE
                        (Port 8000)
                            |
                            v
                      ROBOFLOW MODEL
```

### Backend Architecture

The Spring Boot backend follows a layered architecture:

- **Controller Layer:** Exposes REST endpoints and handles HTTP requests and responses.
- **Service Layer:** Implements business logic, validation, and claim workflows.
- **Repository Layer:** Uses Spring Data JPA to interact with database entities.
- **DTO Layer:** Transfers structured request and response data between frontend and backend.
- **Security Layer:** Handles authentication and role-based authorization.

The React frontend communicates exclusively with the Spring Boot backend. The backend handles database operations and communicates with the AI service when damage assessment is requested.

## 🔄 Major Workflows

### 1. Insurance Policy Purchase
1. Policyholder registers an account.
2. Registers a vehicle.
3. Requests an insurance quote.
4. Backend calculates the premium based on the selected coverage.
5. Policyholder completes the simulated payment.
6. The policy is issued and displayed on the dashboard.

### 2. Claim Processing
1. Policyholder reports an insurance claim.
2. Claim is registered with an initial status.
3. Administrator assigns an adjuster.
4. Adjuster reviews claim details and supporting evidence.
5. AI service analyzes vehicle damage images.
6. Adjuster investigates and records a claim decision.
7. Approved claims proceed to settlement.
8. Payout is simulated and eligible claims can be closed.

## 🗄️ Database Design

MotorSure uses MySQL with Spring Data JPA and Hibernate to manage relational data.

The application maps the following 12 database tables:

- `users`
- `customers`
- `vehicles`
- `policies`
- `coverages`
- `claims`
- `claim_evidence`
- `damage_assessments`
- `claim_activities`
- `claim_decisions`
- `settlements`
- `audit_logs`

The database maintains relationships between users, customers, vehicles, policies, and claims to preserve data consistency.

**Note:** Hibernate is configured with `ddl-auto: validate`. The required database tables must exist before starting the backend.

## ⚙️ Getting Started

### Prerequisites

Install the following:

- Java 21
- Node.js and npm
- MySQL
- Python 3
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/Nihal-nayak/motor-insurance-system.git
cd motor-insurance-system
```

Ensure the repository contains the `frontend`, `backend`, and `ai-service` directories.

### 2. Configure MySQL

Create the database:

```sql
CREATE DATABASE motor_insurance_db;
```

Configure your database credentials using the backend environment variables.

Required environment variables:

```env
DB_USERNAME=your_mysql_username
DB_PASSWORD=your_mysql_password
JWT_SECRET=your_secure_jwt_secret
```

Optional configuration:

```env
JWT_EXPIRATION_MS=86400000
JWT_ISSUER=motor-insurance-platform
APP_AI_DAMAGE_ASSESSMENT_BASE_URL=http://localhost:8000
```

Do not commit actual credentials, API keys, or `.env` files to GitHub.

### 3. Start the Spring Boot Backend

Open a terminal:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Backend runs at:

`http://localhost:8080`

### 4. Start the AI Service

Open another terminal:

```bash
cd ai-service
python -m venv venv
```

Activate the virtual environment.

**Windows:**
```powershell
.\venv\Scripts\Activate.ps1
```

**Linux / macOS:**
```bash
source venv/bin/activate
```

Install dependencies:

```bash
pip install -r requirements.txt
pip install inference-sdk python-dotenv
```

Configure the required Roboflow credentials in your local `.env` file:

```env
ROBOFLOW_API_KEY=your_api_key
ROBOFLOW_WORKSPACE=your_workspace
ROBOFLOW_WORKFLOW_ID=your_workflow_id
```

Start FastAPI:

```bash
python -m uvicorn app.main:app --host 0.0.0.0 --port 8000
```

AI service documentation:

`http://localhost:8000/docs`

### 5. Start the React Frontend

Open another terminal:

```bash
cd frontend
npm install
npm run dev
```

Frontend runs at:

`http://localhost:5173`

## 🔐 Authentication & Authorization

MotorSure uses JWT-based authentication and role-based access control.

- Passwords are hashed using BCrypt.
- Authenticated requests include a Bearer token.
- Role-based access separates Policyholder, Adjuster, and Admin functionality.
- Backend endpoints enforce authorization and resource ownership.
- Stateless authentication is implemented using Spring Security.

## 💳 Payment Disclaimer

The application currently uses simulated payment and payout workflows for demonstration purposes. No real financial transactions are processed.

## 📌 Project Scope

MotorSure is an academic and portfolio project developed to demonstrate full-stack application development, REST API integration, relational database design, authentication, role-based workflows, and AI service integration.

It is not connected to a real insurance provider and is not intended for processing actual insurance claims or payments.

## 🔮 Future Enhancements

- AI-assisted fraud risk assessment.
- Integration with cloud-based evidence storage.
- Real payment gateway integration.
- Automated claim status notifications.
- Advanced administrative analytics.
- Docker-based deployment.

## 👨‍💻 Author

**Nihal Prakash Nayak**

B.Tech – Computer Science and Engineering

[GitHub](https://github.com/Nihal-nayak)

---

⭐ If you find this project interesting, feel free to explore the repository and its implementation.

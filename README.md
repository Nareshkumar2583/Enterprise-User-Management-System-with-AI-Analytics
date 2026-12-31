# 🚀 Enterprise User Management System with AI Analytics

[![CI Pipeline](https://github.com/Nareshkumar2583/Enterprise-User-Management-System-with-AI-Analytics/actions/workflows/main.yml/badge.svg)](https://github.com/Nareshkumar2583/Enterprise-User-Management-System-with-AI-Analytics/actions/workflows/main.yml)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.2-brightgreen)
![React](https://img.shields.io/badge/React-19-61DAFB)
![FastAPI](https://img.shields.io/badge/FastAPI-ML%20Service-009688)
![MongoDB](https://img.shields.io/badge/Database-MongoDB-47A248)

## 📌 Project Overview
The **Enterprise User Management System with AI Analytics** is a full-stack web application designed to manage users, tasks, sprints, and support tickets within an organization. It integrates a **Spring Boot 3** backend, **React 19 + Vite** dashboard, and **FastAPI** machine learning microservice to deliver real-time risk scoring, anomaly detection, burnout analysis, and intelligent task allocation.

---

## 🏗️ Architecture

```mermaid
flowchart LR
    UI["React 19 + Vite Dashboard"] -->|JWT REST API| API["Spring Boot 3.3.2 Backend"]
    API -->|Spring Data MongoDB| DB[("MongoDB")]
    API -->|RestClient + Fallback| ML["FastAPI ML Microservice"]
    API -->|Async ApplicationEvent| AUDIT["Audit Log Listener"]
    API -->|Actuator + OpenAPI| OPS["Health & Swagger UI"]
```

---

## 🌟 Key Features

### 🧑‍💼 Admin & User Management Dashboard
- **Server-Side Paginated & Filtered User Directory**: Filter by search query (name, email, department), role (`ADMIN` / `USER`), account status (`ACTIVE` / `BLOCKED`), AI risk level, and behavioral segment.
- **Inline Quick Actions & AI Inspector Drawer**: Promote/Demote roles, Suspend/Restore accounts, Delete users, or inspect AI risk/burnout/engagement metrics in a slide-over drawer.
- **Bulk User Operations**: Select multiple users to perform bulk Promote, Demote, Block, Unblock, or Delete actions.
- **Create User Modal**: Create users directly from the dashboard with Jakarta Bean Validation and RFC 7807 `ProblemDetail` error feedback.
- **Live System Health Strip**: Displays real-time status for the Spring Boot API, MongoDB, and FastAPI ML Service.
- **AI Task Allocation & CSV Export**: Match projects to employees and export user reports.

### 🌱 Modern Spring Boot Concepts Included
- **Spring Boot Actuator & Custom `HealthIndicator`**: Exposes `/actuator/health` and `/api/admin/system-health` with a custom [MlServiceHealthIndicator](backend-springboot/enterprise-ai-backend/src/main/java/com/example/enterprise_ai_backend/health/MlServiceHealthIndicator.java).
- **Spring `ApplicationEventPublisher` + `@Async`**: Decoupled asynchronous audit logging via [UserManagementEvent](backend-springboot/enterprise-ai-backend/src/main/java/com/example/enterprise_ai_backend/event/UserManagementEvent.java) and [UserAuditEventListener](backend-springboot/enterprise-ai-backend/src/main/java/com/example/enterprise_ai_backend/event/UserAuditEventListener.java).
- **RFC 7807 `ProblemDetail` (`@RestControllerAdvice`)**: Standardized validation and runtime error responses in [GlobalExceptionHandler](backend-springboot/enterprise-ai-backend/src/main/java/com/example/enterprise_ai_backend/exception/GlobalExceptionHandler.java).
- **Spring Security `@EnableMethodSecurity` + `@PreAuthorize`**: Method-level RBAC alongside stateless JWT authentication.
- **Spring `RestClient` with Graceful Fallback**: Calls the FastAPI ML service and falls back cleanly if the ML service is offline.
- **Springdoc OpenAPI / Swagger UI**: Interactive API docs at `/swagger-ui.html`.

### 👤 User Features
- Secure JWT login and registration
- Personal dashboard with task overview, Kanban board, and sprint tracking
- Time tracking, daily planner, and calendar
- Support ticket submission and AI assistant

### 🤖 AI / ML Features
- Risk prediction, churn probability, and K-Means behavioral segmentation
- Isolation Forest anomaly detection
- Burnout detection and workload analysis
- AI-based ticket classification and task allocation

---

## 📂 Repository Structure

```text
├── backend-springboot/enterprise-ai-backend/   # Java 17 + Spring Boot 3.3.2 API
├── frontend-react/enterprise-ai-frontend/      # React 19 + Vite frontend
├── ml-fastapi/                                 # FastAPI + scikit-learn ML microservice
├── .github/workflows/main.yml                  # CI pipeline (Maven, Vite, Python)
├── .env.example                                # Environment variable template
├── docker-compose.yml                          # One-command full-stack setup
└── CONTRIBUTING.md                             # Contributor setup & PR guide
```

---

## ▶️ Quick Start

### Option 1: Docker Compose (Recommended for Contributors)
1. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
2. Start MongoDB, FastAPI ML Service, Spring Boot Backend, and React Frontend:
   ```bash
   docker compose up
   ```

### Option 2: Run Services Manually

#### 1. Backend (Spring Boot)
```bash
cd backend-springboot/enterprise-ai-backend
./mvnw spring-boot:run
```
- **API**: `http://localhost:8080`
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **Actuator Health**: `http://localhost:8080/actuator/health`

#### 2. ML Service (FastAPI)
```bash
cd ml-fastapi
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```
- **ML Service**: `http://localhost:8000`

#### 3. Frontend (React + Vite)
```bash
cd frontend-react/enterprise-ai-frontend
npm install
npm run dev
```
- **Frontend**: `http://localhost:5173`

---

## 🔑 Key Admin API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/admin/users/paged` | Paginated & filtered user directory |
| `POST` | `/api/admin/users` | Create a new user (validated) |
| `POST` | `/api/admin/users/bulk` | Bulk `PROMOTE`, `DEMOTE`, `BLOCK`, `UNBLOCK`, `DELETE` |
| `GET` | `/api/admin/system-health` | Live Backend, MongoDB, and ML Service health |
| `PUT` | `/api/admin/users/{id}/promote` | Promote user to `ADMIN` |
| `PUT` | `/api/admin/users/{id}/block` | Suspend user account |

---

## 🤝 Contributing
Contributions are welcome! Please read [CONTRIBUTING.md](./CONTRIBUTING.md) before opening a pull request.

---

![Admin Dashboard](./Image/AdminDashboard.png)
![User Dashboard](./Image/UserDashboard.png)

🧑‍💻 **Author**  
Naresh Kumar S — Full Stack Developer | Java | React | AI-Driven Applications

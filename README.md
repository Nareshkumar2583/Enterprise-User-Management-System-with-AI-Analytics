# 🚀 Enterprise User Management System with AI Analytics

## 📌 Project Overview
The Enterprise User Management System with AI Analytics is a full-stack web application designed to manage users, tasks, sprints, and support tickets within an organization. It integrates Artificial Intelligence to provide smart insights such as risk detection, anomaly detection, burnout analysis, and predictive project insights.

---

## 🌟 Key Features

### 👤 User Features
- Secure login and authentication (JWT)
- Personal dashboard with task overview, Kanban board, and sprint tracking
- Time tracking, daily planner, and calendar
- Raise and track support tickets
- AI assistant and growth insights

### 🧑‍💼 Admin & User Management Dashboard
- **Server-Side Paginated & Filtered User Directory** (filter by role, status, AI risk level, and behavioral segment)
- **Inline Quick Actions** (Promote, Demote, Suspend/Restore, Delete, and Slide-Over AI Inspector Drawer)
- **Bulk User Operations** (multi-select Promote, Demote, Block, Unblock, Delete)
- **Create User Modal** with Jakarta Bean Validation & RFC 7807 `ProblemDetail` error reporting
- **Live System Health Strip** powered by Spring Boot Actuator (`Backend`, `MongoDB`, `ML Service`)
- **Asynchronous Audit Trail** via Spring `ApplicationEventPublisher` + `@Async`
- **Interactive OpenAPI / Swagger UI** at `http://localhost:8080/swagger-ui.html`
- CSV export & AI Task Allocation

### 🤖 AI / ML Features
- AI-based ticket classification and routing
- Risk prediction, churn probability, and behavioral segmentation
- Anomaly detection for security
- Burnout detection using workload analysis
- AI assistant for quick system queries

---

## 🧱 Tech Stack

- **Frontend**: React 19, Vite, Recharts, Axios, jsPDF, XLSX (`frontend-react/enterprise-ai-frontend/`)
- **Backend**: Java 17, Spring Boot 3.3.2, Spring Security (JWT + `@EnableMethodSecurity`), Spring Data MongoDB, Spring Boot Actuator, Springdoc OpenAPI (`backend-springboot/enterprise-ai-backend/`)
- **AI/ML**: FastAPI, scikit-learn, River (`ml-fastapi/`)
- **Database**: MongoDB

---

## ▶️ How to Run the Project

### Option 1: Docker Compose (Recommended for Contributors)
1. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
2. Start all services:
   ```bash
   docker compose up
   ```

### Option 2: Run Services Manually

#### 1. Backend (Spring Boot)
```bash
cd backend-springboot/enterprise-ai-backend
./mvnw spring-boot:run
```
- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Actuator Health: `http://localhost:8080/actuator/health`

#### 2. ML Service (FastAPI)
```bash
cd ml-fastapi
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```
- ML Service: `http://localhost:8000`

#### 3. Frontend (React + Vite)
```bash
cd frontend-react/enterprise-ai-frontend
npm install
npm run dev
```
- Frontend: `http://localhost:5173`

---

## 🤝 Contributing
See [CONTRIBUTING.md](./CONTRIBUTING.md) for local setup, testing commands, and PR guidelines.

---

![Admin Dashboard](./Image/AdminDashboard.png)
![User Dashboard](./Image/UserDashboard.png)

🧑‍💻 **Author**  
Naresh Kumar S — Full Stack Developer | Java | React | AI-Driven Applications

# Contributing to Enterprise User Management System with AI Analytics

Thank you for your interest in contributing! This guide helps you set up the project locally and submit clean pull requests.

## Repository Structure

- `backend-springboot/enterprise-ai-backend/` — Java 17 + Spring Boot 3.3.2 REST API (MongoDB, Spring Security + JWT, Actuator, OpenAPI, Application Events)
- `frontend-react/enterprise-ai-frontend/` — React 19 + Vite frontend dashboard
- `ml-fastapi/` — FastAPI + scikit-learn ML microservice for risk, churn, burnout, and anomaly detection

## Quick Start (Local Development)

1. Copy `.env.example` to `.env` and adjust values if needed.
2. Start all services with Docker Compose:
   ```bash
   docker compose up
   ```
   Or run each service manually:
   - **Backend**:
     ```bash
     cd backend-springboot/enterprise-ai-backend
     ./mvnw spring-boot:run
     ```
     Swagger UI: `http://localhost:8080/swagger-ui.html`
     Actuator Health: `http://localhost:8080/actuator/health`
   - **ML Service**:
     ```bash
     cd ml-fastapi
     pip install -r requirements.txt
     uvicorn main:app --reload --port 8000
     ```
   - **Frontend**:
     ```bash
     cd frontend-react/enterprise-ai-frontend
     npm install
     npm run dev
     ```

## Running Tests Before Opening a PR

- **Backend**: `cd backend-springboot/enterprise-ai-backend && ./mvnw test`
- **Frontend**: `cd frontend-react/enterprise-ai-frontend && npm run lint && npm run build`

## Pull Request Guidelines

- Branch from `main` using a descriptive name (`feat/...`, `fix/...`, `docs/...`).
- Keep secrets and `.env` files out of commits.
- Ensure CI checks pass before requesting review.

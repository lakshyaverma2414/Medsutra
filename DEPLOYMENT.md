# MedSutra Local and Deployment Runbook

## Local option A: Docker Compose

From the project root:

```bash
docker compose up --build
```

Services:
- Frontend: http://localhost:5173
- Spring Boot API: http://localhost:3000
- FastAPI AI: http://localhost:8000
- PostgreSQL: localhost:5432
- Ollama: localhost:11434

For the first AI run, pull the configured Ollama model inside the Ollama container:

```bash
docker compose exec ollama ollama pull llama3.2
```

## Local option B: run services separately

1. PostgreSQL
2. `backend`: `mvn spring-boot:run`
3. `ai`: `uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload`
4. `frontend`: `npm run dev`

## Production

Use managed PostgreSQL and separate deployments for the frontend, Spring Boot API and FastAPI AI service. Set secrets through the hosting provider's secret manager.

Required backend settings:

```env
DATABASE_URL=jdbc:postgresql://<managed-db-host>:5432/<db>
DB_USER=<db-user>
DB_PASSWORD=<db-password>
JWT_SECRET=<long-random-secret>
CORS_ALLOWED_ORIGINS=https://<frontend-domain>
AI_EMERGENCY_API_URL=https://<ai-domain>/triage
AI_SERVICE_URL=https://<ai-domain>
JPA_DDL_AUTO=validate
SEED_DEMO_DATA=false
```

The deployment should expose HTTPS at the edge/reverse proxy. Do not expose PostgreSQL publicly. Restrict CORS to the actual frontend origin.

## Health checks

Spring Boot: `/actuator/health`

FastAPI: use its existing root/health endpoints as provided by the AI service.

Before production rollout, run API smoke tests for authentication, patients, doctors, appointments, emergency, transfers, blood stock, HMS reports and AI connectivity.

# MedSutra Java Backend

Java 21 + Spring Boot modular-monolith backend for MedSutra.

## Stack
- Java 21
- Spring Boot 3.5
- Spring Security + JWT
- Spring Data JPA + Hibernate
- PostgreSQL
- Maven

## Local setup

1. Start PostgreSQL and create a database named `medsutra`.
2. Set environment variables if your PostgreSQL credentials differ:

```env
DATABASE_URL=jdbc:postgresql://localhost:5432/medsutra
DB_USER=postgres
DB_PASSWORD=your_password
JWT_SECRET=replace-with-a-long-random-secret
CORS_ALLOWED_ORIGINS=http://localhost:5173
SEED_DEMO_DATA=true
```

3. Run:

```powershell
mvn spring-boot:run
```

The API runs on `http://localhost:3000`.

The first startup seeds demo hospitals/doctors/resources/blood stock when the database is empty. Demo hospital password: `pass123`.

## Production

Use a managed PostgreSQL instance, a strong `JWT_SECRET`, explicit `DATABASE_URL`, `CORS_ALLOWED_ORIGINS`, and set `JPA_DDL_AUTO=validate` after the deployment migration process is established. Do not use the development JWT secret in production.

## Main API areas

- `/auth`
- `/hospitals`
- `/resources`
- `/blood-stock`
- `/patients`
- `/doctors`
- `/emergencies`
- `/transfers`
- `/blood-transfers`
- `/appointments`
- `/medical-records`
- `/prescriptions`
- `/lab`
- `/pharmacy`
- `/wards`
- `/billing`
- `/ambulances`
- `/notifications`
- `/reports`
- `/ai`
- `/user/emergency`
- `/route-proxy`

`backend-legacy` is retained as the original Node.js/Express/Prisma implementation for migration reference and rollback during development.

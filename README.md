# Payroll Accounting Software

A payroll calculator for Swiss payslips (AHV, ALV, PK, BU/NBU, child allowances) with a German user interface.

## About this project

The application itself is an old school project. Everything around it was added on top: the DevOps part (containers, CI), the new backend and the authentication.

## Container architecture

Four Docker containers, started together with `docker compose`:

| Service    | Role                                                                                        |
|------------|---------------------------------------------------------------------------------------------|
| `proxy`    | nginx reverse proxy, the only entry point (port 8080): `/` → frontend, `/backend/` → backend |
| `frontend` | serves the static frontend                                                                  |
| `backend`  | Spring Boot REST API                                                                        |
| `database` | PostgreSQL for local development and CI (the real data lives on Neon)                        |

<img src="frontend/assets/Containers_digramm.drawio.png" width="600" alt="Container architecture" />

## CI pipeline

Every push and pull request runs through GitHub Actions in 3 jobs:

1. **Formatting check:** Prettier (frontend) and clang-format (Java)
2. **Build and test:** builds all containers, runs the unit tests and a smoke test
3. **Package:** on `main` only, pushes the images to GHCR, tagged `1.<run number>`

## CD pipeline (planned)

Planned after the REST API: a self-hosted runner on an old laptop pulls the images from GHCR and deploys them. The laptop is only online when it's plugged in.

## Database schema

Before implementing the database, I analysed the data and made two diagrams that the schema is built on: an ERD and a relational model.

### ERD

<img src="frontend/assets/ERD%20Diagramm.png" width="300" alt="ERD" />

There are two entities: users and payslips. A user enters payslips, which then get stored. One user can have many payslips, and every payslip belongs to exactly one user.

### Relational model

<img src="frontend/assets/RM%20Diagramm.png" width="400" alt="Relational model" />

This results in two tables: `users` has `id` as its primary key, and `payslips` references it through the foreign key `user_id`.
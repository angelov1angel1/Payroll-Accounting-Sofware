# Payroll Accounting Software

A payroll calculator for Swiss payslips (AHV, ALV, PK, BU/NBU, child allowances) with a German user interface.

## About this project

This project started as a school project. The original was only a frontend that calculated the payslips in the browser. I picked it up afterwards and built everything around it myself:

- **Docker:** the app runs in containers, started with one `docker compose` command
- **CI pipeline:** GitHub Actions checks the formatting, builds, tests and packages every change
- **External database:** the data is stored in PostgreSQL on Neon instead of the browser
- **REST API:** a Spring Boot backend between the frontend and the database
- **Authentication:** passwords are hashed with bcrypt, and logged-in users get a JWT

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

Planned next: a self-hosted runner on an old laptop pulls the images from GHCR and deploys them. The laptop is only online when it's plugged in.

## Database schema

Before implementing the database, I analysed the data and made two diagrams that the schema is built on: an ERD and a relational model.

### ERD

<img src="frontend/assets/ERD%20Diagramm.png" width="300" alt="ERD" />

There are two entities: users and payslips. A user enters payslips, which then get stored. One user can have many payslips, and every payslip belongs to exactly one user.

### Relational model

<img src="frontend/assets/RM%20Diagramm.png" width="400" alt="Relational model" />

This results in two tables: `users` has `id` as its primary key, and `payslips` references it through the foreign key `user_id`.

## REST API

nginx forwards everything under `/backend/` to the backend, so `/auth/login` is called as `/backend/auth/login`.

| Method   | Path                            | What it does                        | Needs login |
|----------|---------------------------------|-------------------------------------|-------------|
| `POST`   | `/auth/register`                | creates a user                      | no          |
| `POST`   | `/auth/login`                   | checks the password, returns a JWT  | no          |
| `GET`    | `/users/{id}`                   | gets the profile                    | yes         |
| `PUT`    | `/users/{id}`                   | saves the profile                   | yes         |
| `GET`    | `/users/{id}/payslips`          | gets all payslips, calculated       | yes         |
| `POST`   | `/users/{id}/payslips`          | saves a new payslip                 | yes         |
| `DELETE` | `/users/{id}/payslips/{slipId}` | deletes one payslip                 | yes         |
| `DELETE` | `/users/{id}/payslips`          | deletes all payslips of the user    | yes         |

The backend checks every input again with the same rules as the frontend, and the limits match the column sizes in `shema.sql`.

## Authentication

### Password hashing

Passwords are never stored as plain text. When a user registers, the password is hashed with **bcrypt** (cost 14) and only the hash goes into the database. At login, bcrypt hashes the entered password again and compares it with the stored hash.

bcrypt only reads the first 72 bytes of a password, so the backend refuses longer passwords instead of cutting them off silently (an `ä` already counts as 2 bytes).

### JWT

After a successful login the backend returns a **JWT** (JSON Web Token). I wrote it myself without a library to understand how it works:

1. **Header:** `{"alg":"HS256","typ":"JWT"}`
2. **Payload:** the user id (`sub`) and when the token expires (`exp`, after 1 hour)
3. **Signature:** an HMAC-SHA256 of header and payload with a secret only the backend knows

The frontend saves the token and sends it with every request as `Authorization: Bearer <token>`. A `TokenInterceptor` checks every request to `/users/...`:

- no token, a changed token or an expired token → **401**, and the frontend sends the user back to the login page
- a valid token, but for a different user than the one in the URL → **403**, so nobody can read someone else's payslips

The secret is generated randomly every time the backend starts, so after a restart everyone has to log in again.

## Running it locally

You need Docker. Then:

```bash
docker compose up --build
```

Open http://localhost:8080. Without any settings the backend uses the local `database` container, and `shema.sql` creates the tables on the first start.

To use an external database like Neon instead, set these environment variables (for example in a `.env` file next to `docker-compose.yml`):

```env
DB_URL=jdbc:postgresql://<host>/<database>?sslmode=require
DB_USER=<user>
DB_PASSWORD=<password>
```

### Tests

The backend tests run with Maven. The repository tests use Testcontainers, so Docker has to be running:

```bash
cd backend
mvn test
```

### Formatting

Before pushing, run `scripts/code_formating.bat`. It formats the frontend with Prettier and the Java code with clang-format, the same check the CI pipeline runs.

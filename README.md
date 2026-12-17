# Payroll Accounting Software

A payroll calculator for Swiss payslips (AHV, ALV, PK, BU/NBU, child allowances), with a German user interface.

## Current state

The app currently runs **only in the browser**: plain HTML, Bootstrap (via CDN) and vanilla JavaScript.
There is no backend yet. Users, profiles and payslips are stored in the browser's `localStorage`
(the login session also uses `sessionStorage`). Clearing the browser data clears everything.

```
frontend/
├── index.html      start page
├── pages/          auth, eingabe, ausgabe, profil
├── logic/          JavaScript
├── styles/         CSS
└── assets/         images
```

To try it locally, serve the `frontend/` folder as the web root with any static server, for example:

```
cd frontend
python -m http.server 8080
```

Then open http://localhost:8080/.

## Planned architecture (not implemented yet)

Four Docker containers, started together with `docker compose`:

| Container  | Role                                                                 |
|------------|----------------------------------------------------------------------|
| `nginx`    | nginx, the single entry point                                        |
| `frontend` | serves the static frontend                                           |
| `backend`  | Spring Boot REST API                                                 |
| `db`       | PostgreSQL for local development and CI (the real data lives on Neon) |

Here is a visual diagram of the container architecture:

<img src="frontend/assets/Containers_digramm.drawio.png" width="600" style="max-width: 100%; height: auto;" />

## CI/CD (planned)

Build, test and deployment pipeline with GitHub Actions.

## About this project

The application itself is an old school project. The DevOps part (containers, CI/CD) is my own work.

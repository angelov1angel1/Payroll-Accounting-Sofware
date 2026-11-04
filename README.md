# Personal-Website-
Website about myself

In this repo there is going to be a website about myself. There are two goals: 

1. Create a Application that does the Payroll Accounting

2. A CI/CD Pipline that test and deploys my website


# Application 

## Backend (Python + PostgreSQL)

1. Copy `.env.example` to `.env` and set `DATABASE_URL` to your external PostgreSQL database.
2. Install dependencies: `pip install -r backend/requirements.txt`
3. Start the API: `python backend/main.py` (the `payroll_records` table is created automatically)

Endpoints:

| Method | Path | Description |
|--------|------|-------------|
| GET  | `/api/health` | API + database connection check |
| POST | `/api/payroll/calculate` | Calculate a payslip without saving it |
| POST | `/api/payroll` | Calculate and save a payslip |
| GET  | `/api/payroll?username=NAME` | List saved payslips for a user |

# CI/CD Pipeline 

                GitHub
                   │
        Push to feature branch
                   │
        GitHub Actions (CI)
      ┌─────────────────────┐
      │ Install dependencies│
      │ Run lint            │
      │ Run tests           │
      │ Build website       │
      └─────────────────────┘
                   │
           Merge into main
                   │
             Jenkins (CD)
      ┌─────────────────────┐
      │ Pull latest code    │
      │ Build Docker image  │
      │ Deploy container    │
      │ Restart website     │
      └─────────────────────┘
                   │
             Personal Website

# OneDrop

**OneDrop** is a blood donation app that connects donors with patients. Recipients post blood requests,
compatible donors find and accept them, and both sides track the result.

Spring Boot 3.5 (Java 21), PostgreSQL, JWT login, and a static HTML/JavaScript frontend served by the same app.

## Deploy to Render

1. Push this project to a GitHub repository, with `pom.xml`, `Dockerfile` and `render.yaml` at the top level.
2. In the Render dashboard choose **New > Blueprint** and pick the repository.
3. Apply it. Render creates the database, builds the Docker image, sets all environment variables
   (including a random `JWT_SECRET`) and starts the app.
4. Open the service URL. `/actuator/health` should report `{"status":"UP"}`.

Limits of Render's free plans (see https://render.com/docs/free):

- The web service sleeps after 15 minutes without traffic, so the next visit takes about a minute.
- A free database **expires 30 days after creation**. Upgrade it if you need to keep the data.
- Only one free database can be active per workspace.

## Run locally

You need Java 21, Maven and PostgreSQL.

```bash
createdb onedrop
cp .env.example .env      # then fill in DB_PASS and JWT_SECRET
mvn spring-boot:run       # http://localhost:8000
mvn verify                # tests use an in-memory database
```

## How a request moves

`PENDING` (waiting) → `MATCHED` (a donor accepted) → `FULFILLED` (the recipient confirmed the donation).
It can also end as `CANCELLED` or `EXPIRED`.

- Urgency limits the deadline: critical within 1 day, high within 3, medium within 7.
- A donor has one active match at a time and must wait more than 90 days between donations.
- An unmatched request expires at its deadline. A matched one stays open 3 more days for confirmation.
- Dates follow `APP_TIME_ZONE` (default `Asia/Dhaka`).

## Code layout

Under `src/main/java/com/LesMiserables/OneDrop/`, one package per feature (`auth`, `user`, `donor`,
`recipient`, `request`, `match`), plus `security`, `config` and `common`.
Controllers handle HTTP, services find and lock data, repositories query it, and `dto` holds what goes
in and out. The rules for a request are in `request/Request.java`.

## API

All endpoints except `/api/auth/**` need `Authorization: Bearer <token>`. The user is always taken
from the token.

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | anyone | get a token |
| `GET /api/users/me` | any | own profile |
| `GET /api/matches` | any | every request you were matched on, with its current status |
| `POST /api/requests`, `GET /api/requests/mine` | recipient | create and list requests |
| `PUT /api/requests/{id}` | recipient | change `requiredBy` |
| `PUT /api/requests/{id}/cancel`, `/complete` | recipient | close a request |
| `DELETE /api/requests/{id}` | recipient | delete (not while matched or once fulfilled) |
| `GET /api/matches/request/{id}` | recipient | compatible, eligible donors |
| `GET /api/donors` | recipient | donor list |
| `GET /api/recipients` | donor | recipient list |
| `GET /api/requests/available` | donor | compatible open requests (`latitude`, `longitude`, `radiusKm` optional) |
| `GET /api/requests/donor/upcoming`, `/history` | donor | own donations |
| `PUT /api/requests/{id}/accept`, `/reject` | donor | accept or withdraw |

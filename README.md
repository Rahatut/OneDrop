# OneDrop

**OneDrop** is a blood donation app. People, hospitals and blood banks post needs for blood, compatible
donors find and accept them, and both sides track the result.

Spring Boot 3.5 (Java 21), PostgreSQL, JWT login, and a static HTML/JavaScript frontend served by the same app.

<<<<<<< HEAD
=======
## Deploy to Render

1. Push this project to a GitHub repository, with `pom.xml`, `Dockerfile` and `render.yaml` at the top level.
2. In the Render dashboard choose **New > Blueprint** and pick the repository.
3. Apply it. Render creates the database, builds the Docker image, sets all environment variables
   (including a random `JWT_SECRET`) and starts the app. It asks you for `ADMIN_EMAIL` and
   `ADMIN_PASSWORD` (8+ characters): that is your administrator account.
4. Open the service URL. `/actuator/health` should report `{"status":"UP"}`.

Limits of Render's free plans (see https://render.com/docs/free):

- The web service sleeps after 15 minutes without traffic, so the next visit takes about a minute.
- A free database **expires 30 days after creation**. Upgrade it if you need to keep the data.
- Only one free database can be active per workspace.

>>>>>>> 320cce2 (new features)
## Run locally

You need Java 21, Maven and PostgreSQL.

```bash
createdb onedrop
cp .env.example .env      # then fill in DB_PASS and JWT_SECRET
mvn spring-boot:run       # http://localhost:8000
mvn verify                # tests use an in-memory database
```

## Add hospitals and blood banks

1. Log in through **Administrator sign in** on the login page.
2. Add each place with its phone number and map position. It gets a staff code.
3. Staff register with **I work at a hospital or blood bank** and that code.

If a code leaks, make a new one and remove anyone who should not be listed. Switching a place off
cancels its open needs. Blood banks can also list units in stock.

## How a request moves

`PENDING` (waiting) → `MATCHED` (a donor accepted) → `FULFILLED` (the requester confirmed the donation).
It can also end as `CANCELLED` or `EXPIRED`.

- Urgency limits the deadline: critical within 1 day, high within 3, medium within 7.
- The donor accepts, the requester gets an in-app alert, and they arrange it by phone.
- The donation must be confirmed by the end of the needed day, or the match and the request expire.
- A donor has one active match at a time and must wait more than 90 days between donations.
- Dates follow `APP_TIME_ZONE` (default `Asia/Dhaka`).

## Medical data and trust score

- Medical details and reports (PDF, JPG, PNG; 5 files of 5 MB) are optional and stored in the database.
- The other side of an active match sees a summary. Uploaded files are served only to their owner.
- All of it is self-reported. OneDrop does not verify it and it does not change who may donate.
  Screening is the hospital's job.
- Trust score = 20 per confirmed donation + 10 per confirmed receipt, up to 100. It is not identity
  verification, and two cooperating accounts could inflate it.

## Code layout

Under `src/main/java/com/LesMiserables/OneDrop/`, one package per feature (`auth`, `user`, `donor`,
`recipient`, `organization`, `request`, `match`, `health`, `notification`, `trust`), plus `security`,
`config` and `common`. Controllers handle HTTP, services find and lock data, repositories query it,
and `dto` holds what goes in and out. The rules for a request are in `request/Request.java`.

## API

All endpoints except `/api/auth/**` need `Authorization: Bearer <token>`. The user is always taken
from the token.

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | anyone | get a token (staff send `joinCode`) |
| `GET /api/notifications`, `PUT /api/notifications/read?upTo=` | donor, recipient, staff | alerts |
| `GET /api/organizations` | any signed in | hospitals and blood banks |
| `GET`, `PUT /api/users/me` | donor, recipient | own profile and area |
| `GET`, `PUT /api/health-profile` | donor, recipient | own medical details |
| `GET`, `POST /api/health-profile/files`; `GET`, `DELETE .../files/{id}` | donor, recipient | own reports |
| `GET /api/matches` | donor, recipient | every request you were matched on |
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
| `GET /api/staff/organization`, `PUT /api/staff/stock` | staff | own place and stock |
| `GET`, `POST /api/staff/requests`; `PUT .../{id}/cancel`, `/complete` | staff | own needs |
| `GET`, `POST /api/admin/organizations`; `PUT .../{id}/active`, `/code` | admin | manage places |
| `DELETE /api/admin/staff/{id}` | admin | remove a staff member |

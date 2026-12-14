# Interior Design Project System (JDBC + MySQL + Web App)

Simple mini project for managing interior-design work: **clients**, **projects**, and **materials/cost**.  
Backend is plain **Java + JDBC** (no Spring) with a small REST API, and a lightweight web dashboard.

![screenshot](screenshot.png)

## Features

- **Clients** — add/list/delete clients (name, phone, email, city)
- **Projects** — create/list/filter/update status/delete projects
  - fields: client, title, room type, style, budget, status, start/due date, notes
  - status: `PLANNED`, `IN_PROGRESS`, `COMPLETED`
- **Materials** — per-project material list with quantity × unit cost and auto total
- **Dashboard** — stats cards (total, in progress, completed, total budget)
- **JDBC** — all CRUD done with `PreparedStatement` against MySQL

## Tech stack

| Layer | Tech |
|---|---|
| Language | Java 21 |
| Database | MySQL 8.4 |
| DB access | JDBC (`mysql-connector-j`) |
| API | JDK `com.sun.net.httpserver` (no framework) |
| JSON | Gson |
| Frontend | HTML + CSS + vanilla JS (served by the Java app) |
| Build | Maven |

## Project structure

```text
interior-design-jdbc/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/interior/
    │   ├── App.java                 # entry point
    │   ├── db/DB.java               # JDBC connection + schema bootstrap/seed
    │   ├── model/                   # Client, Project, Material
    │   ├── dao/                     # ClientDao, ProjectDao, MaterialDao (JDBC CRUD)
    │   └── web/ApiServer.java       # REST API + static file server
    └── resources/
        ├── schema.sql               # tables
        ├── seed.sql                 # sample data
        └── static/                  # index.html, style.css, app.js
```

## Database schema (3 tables)

- `clients(id, name, phone, email, city)`
- `projects(id, client_id FK, title, room_type, style, budget, status, start_date, due_date, notes)`
- `materials(id, project_id FK, name, quantity, unit_cost)` — cascade delete with project

## How to run

### 1) Start MySQL (Docker)

```bash
docker run -d --name interior-mysql \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=interior_design_db \
  -p 3307:3306 mysql:8.4
```

> Uses port **3307** on the host (so it won’t clash with a local MySQL on 3306).

### 2) Build and run

```bash
mvn -q -DskipTests package
mvn -q exec:java
# or
java -cp "target/classes:$(mvn -q dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/tmp/cp.txt && cat /tmp/cp.txt)" com.interior.App
```

Open: **http://127.0.0.1:5002**

On first run the app creates tables and inserts demo data automatically.

### Configuration (env vars)

| Var | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3307/interior_design_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | JDBC URL |
| `DB_USER` | `root` | DB user |
| `DB_PASS` | `root` | DB password |
| `PORT` | `5002` | Web server port |

## REST API (used by the web app)

- `GET /api/stats`
- `GET/POST /api/clients`, `DELETE /api/clients/{id}`
- `GET/POST /api/projects?status=`, `GET/PUT/DELETE /api/projects/{id}`
- `PATCH /api/projects/{id}/status`
- `GET/POST /api/projects/{id}/materials`, `DELETE /api/materials/{id}`

## Notes

- This is a **mini project** meant to demonstrate JDBC CRUD + a simple web UI.
- No authentication, no ORM — SQL is explicit so the JDBC part is easy to explain/viva.
- To reset demo data: drop and recreate the `interior_design_db` database, then restart the app.

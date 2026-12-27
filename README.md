# TalentLens AI

[![CI](https://github.com/Nitin-Kannan/talentlens-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/Nitin-Kannan/talentlens-ai/actions/workflows/ci.yml)

**AI-powered resume screening that ranks candidates by meaning, not keywords, and explains the top matches. Runs entirely on your own machine.**

> 🚧 **Work in progress.** Being built in public over about 4 weeks. The MVP works end to end, in the browser. See [Progress](#progress).

---

## What it does

A recruiter creates a job and uploads resumes (PDF or Word). TalentLens:

1. **Ranks every resume by meaning.** Resumes and the job description are turned into embeddings, so "Spring Boot developer" matches "Java backend engineer" even with different words.
2. **Explains the best matches.** A local LLM reads the top candidates and returns a score, strengths, gaps and a short reasoning.
3. **Keeps data private.** All AI runs locally through [Ollama](https://ollama.com). No resume leaves the machine.
4. **Keeps recruiters separate.** Each recruiter logs in and sees only their own jobs, resumes and results.

## Screenshots

**Jobs:** create a job and open its workspace.

![Jobs page](docs/screenshots/jobs.png)

**Job workspace:** upload resumes, see them ranked by meaning, and read the AI's evaluation of the top candidates.

![Job workspace with ranking and AI evaluation](docs/screenshots/workspace.png)

## How the scoring works

```mermaid
flowchart LR
    A[Job + resumes] --> B[Extract text<br/>Apache Tika]
    B --> C[Embed text<br/>nomic-embed-text]
    C --> D[Rank all by similarity<br/>pgvector]
    D --> E[Top N]
    E --> F[LLM evaluation<br/>qwen2.5:3b, JSON schema]
    F --> G[Final score<br/>40% similarity + 60% LLM]
```

**Stage 1, ranking:** vector search ranks every resume in milliseconds.
**Stage 2, explaining:** the slower LLM reads only the top candidates and explains each one.

```
final score (0–100) = 0.4 × (similarity × 100) + 0.6 × LLM score
```

**The LLM never invents the score.** It works in two steps:

1. **Once per job:** it reads the job description and lists the must-haves and nice-to-haves, for example "Java and Spring Boot" or "Kafka or RabbitMQ".
2. **For each resume:** it checks every requirement on that same list, first copying the evidence from the resume, then deciding met or not met.

Java then calculates the LLM score:

```
LLM score = 80 × (must-haves met ÷ must-haves) + 20 × (nice-to-haves met ÷ nice-to-haves)
```

Every candidate is judged against the same list, nice-to-haves only count for 20%, a requirement marked met without evidence counts as not met, and each requirement is either a strength or a gap, never both. Every response follows a JSON schema generated from Java records (Ollama's JSON Schema mode), is validated, and is retried once; if it still fails, the candidate is saved as `FAILED` with the reason instead of breaking the request.

### Results

Ten sample resumes (fictional candidates) against a detailed "Senior Java Backend Engineer" job with 8 must-haves and 5 nice-to-haves:

| # | Candidate profile | Similarity | LLM score | Final score |
|---|---|---|---|---|
| 1 | Senior Java engineer | 0.816 | 82 | **81.8** |
| 2 | JVM platform engineer | 0.723 | 72 | **72.1** |
| 3 | Full-stack Java + React | 0.727 | 48 | 57.9 |
| 4 | DevOps / SRE | 0.702 | 48 | 56.9 |
| 5 | Java developer, 3 years | 0.721 | 40 | 52.8 |
| 6 | Node.js backend | 0.725 | 38 | 51.8 |
| 7 | Java fresher | 0.702 | 34 | 48.5 |
| 8 | Python backend | 0.750 | 30 | 48.0 |
| 9 | Data analyst | 0.616 | 0 | 24.6 |
| 10 | Digital marketing | 0.593 | 0 | 23.7 |

The two stages correct each other. By similarity alone, the Python developer ranked 2nd, because the resume shares a lot of backend vocabulary. Once the LLM checked the actual requirements, they dropped to 8th, and the two strongest Java profiles stayed on top. Scores are for ranking candidates against each other, not a pass mark.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Data JPA, Bean Validation |
| AI | Spring AI 2.0.1, Ollama: `nomic-embed-text` (embeddings), `qwen2.5:3b` (evaluation) |
| Database | PostgreSQL 17 + pgvector (Spring AI `VectorStore`, HNSW index, cosine distance) |
| Resume parsing | Apache Tika 3.3 (PDF and DOCX) |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, React Router |
| Security | Spring Security 7, JWT (HS256), BCrypt |
| Testing | JUnit, Mockito, AssertJ, Testcontainers |
| Infrastructure | Docker, Docker Compose, GitHub Actions, RabbitMQ (planned) |

## Planned architecture

```mermaid
flowchart TD
    UI[React frontend] --> GW[API gateway<br/>JWT check]
    GW --> RS[resume-service<br/>jobs, uploads, Tika]
    GW --> AI[ai-matching-service<br/>embed, rank, explain]
    RS -- publish --> MQ[(RabbitMQ)]
    MQ -- consume --> AI
    RS --> DB[(PostgreSQL + pgvector)]
    AI --> DB
    AI --> OL[Ollama]
```

Currently this is a single Spring Boot app. It will be split into services in week 4, with RabbitMQ moving the slow LLM work to the background.

## Progress

- [x] Spring Boot backend connected to PostgreSQL + pgvector (Docker)
- [x] Ollama running local models on GPU
- [x] Job REST API: create, list, get by id
- [x] Consistent error responses (ProblemDetail, RFC 9457)
- [x] Resume upload (PDF, DOCX) with text extraction via Apache Tika
- [x] Embeddings + semantic ranking (Spring AI, `nomic-embed-text`, pgvector)
- [x] LLM evaluation: requirements extracted once per job, evidence-based checks per resume, score calculated in Java
- [x] Resumes scoped to a job, with vector search filtered by job
- [x] React + TypeScript frontend: jobs page and job workspace (upload, ranking, AI evaluation)
- [x] JWT authentication: register, login, and jobs private to their owner
- [x] Login and register pages, protected routes, logout
- [x] Unit tests, plus integration tests against a real PostgreSQL (Testcontainers)
- [x] CI with GitHub Actions on every pull request
- [ ] API docs (Swagger)
- [ ] Microservices + RabbitMQ
- [ ] One-command Docker Compose setup

## Run it locally

**Prerequisites:** Java 21, Node.js 22.22+, Docker Desktop, [Ollama](https://ollama.com)

**1. Models**
```bash
ollama pull qwen2.5:3b
ollama pull nomic-embed-text
```

**2. Backend**
```bash
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```
Spring Boot starts the PostgreSQL + pgvector container automatically from `compose.yaml`, and Spring AI creates the `vector_store` table on first run. Ollama must be running, since resume uploads are embedded and evaluations call the LLM. The API runs on `http://localhost:8081`.

**3. Frontend** (in a second terminal)
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` and create an account. In development, Vite forwards every `/api` request to the backend on port 8081, so no CORS setup is needed.

**Configuration**

| Variable | Default | Purpose |
|---|---|---|
| `JWT_SECRET` | A development-only value in `application.yaml` | Signs the login tokens. Must be at least 32 bytes. Set your own for anything beyond local use. |

## Security

```mermaid
sequenceDiagram
    participant UI as React
    participant API as Spring Boot
    participant DB as PostgreSQL
    UI->>API: POST /api/auth/login
    API->>DB: Find user by email
    API->>API: Compare password with BCrypt hash
    API-->>UI: Signed JWT, valid for 2 hours
    UI->>API: GET /api/jobs + Bearer token
    API->>API: Check signature and expiry
    API->>DB: Jobs where owner = user id from token
    API-->>UI: Only this user's jobs
```

- **Stateless:** there is no server session. Every request carries the token, and only register and login are open.
- **Passwords** are stored as BCrypt hashes, never as plain text.
- **Ownership is part of the query.** Every lookup filters by the user id from the token, so another recruiter's job returns `404`, not `403`. A `403` would confirm that the job exists.
- **Login errors are identical** for an unknown email and a wrong password.

## Tests

```bash
cd backend
./mvnw test        # Windows: mvnw.cmd test
```

Docker must be running. Ollama is not needed, because the tests never call a real model.

| Type | What it covers |
|---|---|
| **Unit** (JUnit, Mockito) | Score calculation, retries on invalid model replies, evidence rules, password hashing, login errors |
| **Integration** (Testcontainers) | The whole app over HTTP with a temporary PostgreSQL + pgvector: missing and forged tokens, and jobs, resumes, matches and evaluations opened by the wrong user |

Every pull request runs these tests, plus the frontend lint, type check and build, in GitHub Actions.

## API

Every endpoint except register and login needs an `Authorization: Bearer <token>` header.

### Authentication

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Create an account (JSON: `email`, `password` of 8 to 72 characters, `fullName`). Returns a token. |
| `POST` | `/api/auth/login` | Log in (JSON: `email`, `password`). Returns a token. |
| `GET` | `/api/auth/me` | The logged-in user |

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresAt": "2026-12-25T07:29:41Z",
  "user": { "id": 1, "email": "recruiter@example.com", "fullName": "Example Recruiter", "role": "RECRUITER" }
}
```

### Jobs

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs` | Create a job (JSON: `title`, `description`) |
| `GET` | `/api/jobs` | List your jobs, newest first |
| `GET` | `/api/jobs/{id}` | Get one job |

```bash
curl -X POST http://localhost:8081/api/jobs \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"title":"Java Backend Developer","description":"Spring Boot, REST APIs, PostgreSQL"}'
```

### Resumes

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs/{jobId}/resumes` | Upload a resume to a job (multipart form field `file`; PDF or DOCX, max 5 MB). The text is also embedded for matching. |
| `GET` | `/api/jobs/{jobId}/resumes` | A job's resumes, newest first, each with a 300-character text preview |
| `GET` | `/api/resumes/{id}` | Get one resume |

```bash
curl -X POST http://localhost:8081/api/jobs/1/resumes \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@my_resume.pdf"
```

### Matching (stage 1)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/jobs/{jobId}/matches?limit=10` | The job's resumes ranked by semantic similarity to its description (limit 1–50). Only that job's resumes are searched, using a metadata filter. |

```json
[
  { "resumeId": 1, "originalFilename": "senior_java.pdf", "similarity": 0.816, "textPreview": "Backend engineer with 6 years of experience building Java and Spring Boot..." },
  { "resumeId": 5, "originalFilename": "python_backend.pdf", "similarity": 0.750, "textPreview": "Backend developer building APIs in Django REST Framework..." }
]
```

### Evaluations (stage 2)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs/{jobId}/evaluations?top=10` | Extracts the job's requirements, checks the top matches (1–10) against them and saves the results. Takes a few seconds per resume. |
| `GET` | `/api/jobs/{jobId}/evaluations` | Saved results, best first (failed ones last) |

Re-running an evaluation updates the existing result for each job and resume pair instead of creating a duplicate.

```json
[
  {
    "matchResultId": 1,
    "resumeId": 1,
    "originalFilename": "senior_java.pdf",
    "status": "DONE",
    "similarityScore": 0.816,
    "llmScore": 82,
    "finalScore": 81.8,
    "strengths": ["Java and Spring Boot: Backend engineer with 6 years of experience building Java and Spring Boot microservices"],
    "gaps": ["AWS or similar cloud platform", "Basic React or frontend knowledge (nice to have)"],
    "reasoning": "Strong match on Java, Spring Boot, PostgreSQL, Kafka and Kubernetes, with no evidence of frontend work."
  }
]
```

### Errors

Every error uses the standard [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) format.

| Situation | Status |
|---|---|
| Missing, invalid or expired token, or a failed login | `401` |
| Job or resume not found, or owned by another user | `404` |
| Email already registered | `409` |
| Invalid fields (with a per-field `errors` map) | `400` |
| Empty file, unsupported type, or no readable text (e.g. a scanned PDF) | `400` |
| File larger than 5 MB | `413` |

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/api/jobs",
  "errors": { "title": "Title is required" }
}
```

## Data model

```mermaid
erDiagram
    USERS ||--o{ JOBS : owns
    JOBS ||--o{ RESUMES : receives
    JOBS ||--o{ MATCH_RESULTS : has
    RESUMES ||--o{ MATCH_RESULTS : "scored in"
    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar role
        timestamp created_at
    }
    JOBS {
        bigint id PK
        bigint owner_id FK
        varchar title
        text description
        timestamp created_at
    }
    RESUMES {
        bigint id PK
        bigint job_id FK
        varchar original_filename
        varchar content_type
        text extracted_text
        timestamp uploaded_at
    }
    MATCH_RESULTS {
        bigint id PK
        bigint job_id FK
        bigint resume_id FK
        varchar status
        double similarity_score
        int llm_score
        double final_score
        text strengths
        text gaps
        text reasoning
        timestamp created_at
    }
```

Resume embeddings live in Spring AI's `vector_store` table, with `resumeId` and `jobId` in each row's metadata. Following the `nomic-embed-text` convention, resumes are embedded with a `search_document:` prefix and job descriptions are searched with a `search_query:` prefix.

## Project structure

```
backend/src/main/java/com/talentlens/backend
├── auth/      Register, login, token creation (TokenService)
├── common/    GlobalExceptionHandler (shared error handling)
├── job/       Job entity, repository, service, controller, DTOs
├── matching/  Vector ranking, requirement extraction and checks (LlmEvaluator), MatchResult entity, controllers
├── resume/    Resume entity, repository, service, controller, DTO, TextExtractor (Tika)
├── security/  SecurityConfig, JWT settings, 401 responses, @CurrentUserId
└── user/      User entity, Role, repository, DTO

frontend/src
├── api.ts         Types mirroring the backend DTOs, and one function per endpoint
├── session.ts     Login state, kept in localStorage
├── pages/         AuthPage, JobsPage, JobWorkspacePage
└── components/    EvaluationCard, ErrorBanner, RequireAuth
```

The backend is organised by feature, with the same layers in each: controller → service → repository → entity, and records for request and response DTOs. The frontend reads the backend's ProblemDetail errors, so validation messages show next to the right form field.

## Known limitations

- The 3B model still makes occasional mistakes: it sometimes reuses the same piece of evidence for several requirements, or counts a related skill too generously (the DevOps profile above edges past the 3-year Java developer). Detailed job descriptions help, and the requirement list keeps mistakes visible instead of hidden in a single number.
- Stage 1 favours resumes with similar wording, so evaluating the top 10 rather than the top 5 matters: it lets stage 2 correct the order.
- Evaluations run synchronously for now, so the request waits for the LLM. This moves to a background queue (RabbitMQ) in week 4.
- The login token is kept in `localStorage`, which scripts on the page can read. An `HttpOnly` cookie would be safer, but needs CSRF protection. The 2-hour expiry limits the risk.
- There is one role (`RECRUITER`) and no password reset yet.
- Scanned resumes (images) are rejected, since there is no text to extract. OCR is out of scope.

## Author

**Nitin Kannan**, Java Full Stack Developer
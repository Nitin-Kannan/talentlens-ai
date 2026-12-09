# TalentLens AI

**AI-powered resume screening that ranks candidates by meaning, not keywords, and explains the top matches. Runs entirely on your own machine.**

> 🚧 **Work in progress.** Being built in public over about 4 weeks. See [Progress](#progress) for what works today.

---

## What it does

A recruiter creates a job and uploads resumes (PDF or Word). TalentLens:

1. **Ranks every resume by meaning.** Resumes and the job description are turned into embeddings, so "Spring Boot developer" matches "Java backend engineer" even with different words.
2. **Explains the best matches.** A local LLM reads the top 10 and returns a score, strengths, gaps and a short reasoning.
3. **Keeps data private.** All AI runs locally through [Ollama](https://ollama.com). No resume leaves the machine.

Candidates can also upload their own resume and get a gap report against a job.

## How the scoring works

```mermaid
flowchart LR
    A[Job + resumes] --> B[Extract text<br/>Apache Tika]
    B --> C[Embed text<br/>nomic-embed-text]
    C --> D[Rank all by similarity<br/>pgvector]
    D --> E[Top 10]
    E --> F[LLM evaluation<br/>qwen2.5:3b, JSON]
    F --> G[Final score<br/>40% similarity + 60% LLM]
```

Vector search ranks hundreds of resumes in milliseconds. The slower LLM is only used where it matters: explaining the candidates a recruiter will actually read.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Data JPA, Bean Validation |
| AI | Spring AI 2.0, Ollama (`qwen2.5:3b`, `nomic-embed-text`) |
| Database | PostgreSQL 17 + pgvector |
| Resume parsing | Apache Tika 3.3 (PDF and DOCX) |
| Frontend (planned) | React, TypeScript, Vite, Tailwind |
| Security (planned) | Spring Security + JWT |
| Infrastructure | Docker, Docker Compose, RabbitMQ (planned), GitHub Actions (planned) |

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

Currently this is a single Spring Boot app. It will be split into services in week 4.

## Progress

- [x] Spring Boot backend connected to PostgreSQL + pgvector (Docker)
- [x] Ollama running local models on GPU
- [x] Job REST API: create, list, get by id
- [x] Consistent error responses (ProblemDetail, RFC 9457)
- [x] Resume upload (PDF, DOCX) with text extraction via Apache Tika
- [ ] Embeddings + semantic ranking
- [ ] LLM evaluation of top matches
- [ ] React frontend
- [ ] JWT authentication with roles
- [ ] Tests, CI, API docs
- [ ] Microservices + RabbitMQ
- [ ] One-command Docker Compose setup

## Run it locally

**Prerequisites:** Java 21, Docker Desktop, [Ollama](https://ollama.com)

```bash
ollama pull qwen2.5:3b
ollama pull nomic-embed-text

cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Spring Boot starts the PostgreSQL + pgvector container automatically from `compose.yaml`. The API runs on `http://localhost:8081`.

## API (so far)

### Jobs

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs` | Create a job (JSON: `title`, `description`) |
| `GET` | `/api/jobs` | List all jobs |
| `GET` | `/api/jobs/{id}` | Get one job |

```bash
curl -X POST http://localhost:8081/api/jobs \
  -H "Content-Type: application/json" \
  -d '{"title":"Java Backend Developer","description":"Spring Boot, REST APIs, PostgreSQL"}'
```

### Resumes

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/resumes` | Upload a resume (multipart form field `file`; PDF or DOCX, max 5 MB) |
| `GET` | `/api/resumes` | List all resumes, each with a 300-character text preview |
| `GET` | `/api/resumes/{id}` | Get one resume |

```bash
curl -X POST http://localhost:8081/api/resumes \
  -F "file=@my_resume.pdf"
```

Example response:
```json
{
  "id": 1,
  "originalFilename": "my_resume.pdf",
  "contentType": "application/pdf",
  "textPreview": "JANE DOE\n\nBackend developer with 3 years of experience in Java...",
  "uploadedAt": "2026-12-09T16:47:38.206Z"
}
```

### Errors

Every error uses the standard [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) format, so clients can handle them the same way.

| Situation | Status |
|---|---|
| Job or resume not found | `404` |
| Invalid job fields (with a per-field `errors` map) | `400` |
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

## Project structure

```
backend/src/main/java/com/talentlens/backend
├── common/    GlobalExceptionHandler (shared error handling)
├── job/       Job entity, repository, service, controller, DTOs
└── resume/    Resume entity, repository, service, controller, DTO, TextExtractor (Tika)
```

Code is organised by feature, with the same layers in each: controller → service → repository → entity, and records for request and response DTOs.

## Author

**Nitin Kannan**, Java Full Stack Developer
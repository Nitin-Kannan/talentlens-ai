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

**Status:** stage 1 (embeddings and ranking) is live. Stage 2 (LLM evaluation and the combined score) is next.

### First result

Two resumes ranked against a "Java Backend Developer" job, by meaning alone, with no keyword rules:

| Resume | Similarity |
|---|---|
| Java Full Stack Developer | **0.631** |
| Business Analyst | 0.515 |

Scores are cosine similarity between embeddings. They are relative: what matters is the order and the gap, not the absolute number.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Data JPA, Bean Validation |
| AI | Spring AI 2.0.1, Ollama (`nomic-embed-text` for embeddings; `qwen2.5:3b` for evaluation, coming next) |
| Database | PostgreSQL 17 + pgvector (Spring AI `VectorStore`, HNSW index, cosine distance) |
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
- [x] Embeddings + semantic ranking (Spring AI, `nomic-embed-text`, pgvector)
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

Spring Boot starts the PostgreSQL + pgvector container automatically from `compose.yaml`, and Spring AI creates the `vector_store` table on first run. Ollama must be running, since every resume upload is embedded. The API runs on `http://localhost:8081`.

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
| `POST` | `/api/resumes` | Upload a resume (multipart form field `file`; PDF or DOCX, max 5 MB). The text is also embedded and stored for matching. |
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

### Matching

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/jobs/{jobId}/matches?limit=10` | Resumes ranked by semantic similarity to the job description (limit 1–50, default 10) |

Example response:
```json
[
  {
    "resumeId": 3,
    "originalFilename": "java_developer.pdf",
    "similarity": 0.631,
    "textPreview": "Java Full Stack Developer | Spring Boot | REST APIs..."
  },
  {
    "resumeId": 2,
    "originalFilename": "business_analyst.pdf",
    "similarity": 0.515,
    "textPreview": "Business Analyst with a background in engineering..."
  }
]
```

### Errors

Every error uses the standard [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) format, so clients can handle them the same way.

| Situation | Status |
|---|---|
| Job or resume not found (including matches for an unknown job) | `404` |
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
├── matching/  MatchingService (vector search), MatchingController, RankedResume
└── resume/    Resume entity, repository, service, controller, DTO, TextExtractor (Tika)
```

Code is organised by feature, with the same layers in each: controller → service → repository → entity, and records for request and response DTOs.

## Author

**Nitin Kannan**, Java Full Stack Developer
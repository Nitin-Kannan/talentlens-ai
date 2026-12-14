# TalentLens AI

**AI-powered resume screening that ranks candidates by meaning, not keywords, and explains the top matches. Runs entirely on your own machine.**

> 🚧 **Work in progress.** Being built in public over about 4 weeks. The backend MVP is complete; the frontend is next. See [Progress](#progress).

---

## What it does

A recruiter creates a job and uploads resumes (PDF or Word). TalentLens:

1. **Ranks every resume by meaning.** Resumes and the job description are turned into embeddings, so "Spring Boot developer" matches "Java backend engineer" even with different words.
2. **Explains the best matches.** A local LLM reads the top candidates and returns a score, strengths, gaps and a short reasoning.
3. **Keeps data private.** All AI runs locally through [Ollama](https://ollama.com). No resume leaves the machine.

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

The LLM is forced into a fixed JSON shape with Ollama's JSON Schema mode. Spring AI generates the schema from a Java record. Every answer is also validated (score 0–100, reasoning present) and retried once; if it still fails, the candidate is saved as `FAILED` with the reason instead of breaking the request.

### Results so far

Two resumes against a "Java Backend Developer" job:

| Resume | Similarity | LLM score | Final score |
|---|---|---|---|
| Java Full Stack Developer | 0.631 | 75 | **70.2** |
| Business Analyst | 0.515 | 20 | 32.6 |

The gap grows from 0.12 with similarity alone to 37.6 points once the LLM reads the resumes. Scores are for ranking candidates against each other, not a pass mark.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Data JPA, Bean Validation |
| AI | Spring AI 2.0.1, Ollama: `nomic-embed-text` (embeddings), `qwen2.5:3b` (evaluation) |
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

Currently this is a single Spring Boot app. It will be split into services in week 4, with RabbitMQ moving the slow LLM work to the background.

## Progress

- [x] Spring Boot backend connected to PostgreSQL + pgvector (Docker)
- [x] Ollama running local models on GPU
- [x] Job REST API: create, list, get by id
- [x] Consistent error responses (ProblemDetail, RFC 9457)
- [x] Resume upload (PDF, DOCX) with text extraction via Apache Tika
- [x] Embeddings + semantic ranking (Spring AI, `nomic-embed-text`, pgvector)
- [x] LLM evaluation of top matches with structured JSON output and combined score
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

Spring Boot starts the PostgreSQL + pgvector container automatically from `compose.yaml`, and Spring AI creates the `vector_store` table on first run. Ollama must be running, since resume uploads are embedded and evaluations call the LLM. The API runs on `http://localhost:8081`.

## API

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
| `POST` | `/api/resumes` | Upload a resume (multipart form field `file`; PDF or DOCX, max 5 MB). The text is also embedded for matching. |
| `GET` | `/api/resumes` | List all resumes, each with a 300-character text preview |
| `GET` | `/api/resumes/{id}` | Get one resume |

```bash
curl -X POST http://localhost:8081/api/resumes -F "file=@my_resume.pdf"
```

### Matching (stage 1)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/jobs/{jobId}/matches?limit=10` | Resumes ranked by semantic similarity to the job (limit 1–50) |

```json
[
  { "resumeId": 3, "originalFilename": "java_developer.pdf", "similarity": 0.631, "textPreview": "Java Full Stack Developer | Spring Boot..." },
  { "resumeId": 2, "originalFilename": "business_analyst.pdf", "similarity": 0.515, "textPreview": "Business Analyst with a background in..." }
]
```

### Evaluations (stage 2)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs/{jobId}/evaluations?top=5` | Runs the LLM on the top matches (1–10) and saves the results. Takes a few seconds per resume. |
| `GET` | `/api/jobs/{jobId}/evaluations` | Saved results, best first (failed ones last) |

Re-running an evaluation updates the existing result for each job and resume pair instead of creating a duplicate.

```json
[
  {
    "matchResultId": 1,
    "resumeId": 3,
    "originalFilename": "java_developer.pdf",
    "status": "DONE",
    "similarityScore": 0.631,
    "llmScore": 75,
    "finalScore": 70.2,
    "strengths": ["Strong foundation in Java and Spring Boot", "Experience with REST APIs"],
    "gaps": ["No direct PostgreSQL experience mentioned"],
    "reasoning": "Relevant Spring Boot and REST API experience, but limited evidence of PostgreSQL."
  }
]
```

### Errors

Every error uses the standard [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) format.

| Situation | Status |
|---|---|
| Job or resume not found (including matches and evaluations for an unknown job) | `404` |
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

## Data model

```mermaid
erDiagram
    JOBS ||--o{ MATCH_RESULTS : has
    RESUMES ||--o{ MATCH_RESULTS : "scored in"
    JOBS {
        bigint id PK
        varchar title
        text description
        timestamp created_at
    }
    RESUMES {
        bigint id PK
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

Resume embeddings live in Spring AI's `vector_store` table, linked by `resumeId` in each row's metadata.

## Project structure

```
backend/src/main/java/com/talentlens/backend
├── common/    GlobalExceptionHandler (shared error handling)
├── job/       Job entity, repository, service, controller, DTOs
├── matching/  Vector ranking, LLM evaluation, MatchResult entity, controllers
└── resume/    Resume entity, repository, service, controller, DTO, TextExtractor (Tika)
```

Code is organised by feature, with the same layers in each: controller → service → repository → entity, and records for request and response DTOs.

## Known limitations

- With a very short job description, the 3B model sometimes invents gaps or strengths. Detailed job descriptions give noticeably better explanations.
- Evaluations run synchronously for now, so the request waits for the LLM. This moves to a background queue (RabbitMQ) in week 4.
- Scanned resumes (images) are rejected, since there is no text to extract. OCR is out of scope.

## Author

**Nitin Kannan**, Java Full Stack Developer
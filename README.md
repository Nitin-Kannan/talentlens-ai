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
| Resume parsing | Apache Tika |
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
- [ ] Error handling (ProblemDetail)
- [ ] Resume upload + text extraction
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

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs` | Create a job |
| `GET` | `/api/jobs` | List all jobs |
| `GET` | `/api/jobs/{id}` | Get one job |

Example:
```bash
curl -X POST http://localhost:8081/api/jobs \
  -H "Content-Type: application/json" \
  -d '{"title":"Java Backend Developer","description":"Spring Boot, REST APIs, PostgreSQL"}'
```

## Author

**Nitin Kannan**, Java Full Stack Developer

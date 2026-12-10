# Learning Log

One entry per step: **what** we did, **why** (and the alternative we didn't pick), and **how I'd explain it in an interview**.

---

## Phase 0: Setup

### 0.1 Toolchain
- **What:** Installed JDK 21, Maven, Docker Desktop, AWS CLI, SAM CLI, kubectl, kind and eksctl via Homebrew.
- **Why Java 21:** It's the current LTS release (long-term support, which companies standardize on). It has records for concise DTOs, virtual threads for cheap concurrency and pattern matching. Spring Boot 3 requires Java 17 or newer.
- **Gotcha I hit:** Homebrew's Maven brought in its own Java 27, so `java -version` showed 21 but `mvn -v` showed 27. I fixed it by setting `JAVA_HOME` in `~/.zshrc`. Lesson: build tools read `JAVA_HOME`, not whatever `java` is on your PATH.

### 0.3 Git and GitHub
- **What:** Created the repo with a `.gitignore` and README, made the first commit on `main`, and pushed to GitHub.
- **Why a `.gitignore` first:** It keeps build output (`target/`), IDE files and especially **secrets** (`.env`, AWS keys) out of git. Once a secret is pushed, assume it's leaked; deleting it later doesn't remove it from history.
- **Branching model:** `main` is always deployable. Every change goes on a `feature/...` branch and is merged through a pull request after review and CI.
- **Interview line:** *"We followed a feature-branch workflow: each story got its own branch and went through a PR with at least one review and a green CI build before merging to main."*

---

## Phase 1: Spring Boot REST basics

### 1.1 Service scaffold (issue #1)
- **What:** Generated `transaction-service` (Spring Boot 4.2, Java 21) with web MVC, validation, JPA, Postgres, Flyway and Actuator. Postgres 17 runs locally via `docker-compose.yml`.
- **Why Flyway owns the schema (`ddl-auto: validate`):** Schema changes become versioned SQL files that are reviewed in PRs and applied the same way in every environment. With `ddl-auto: update`, Hibernate silently alters production tables with no history or rollback. Hibernate only *validates* that the entities match.
- **Why env-var config (`${DB_URL:default}`):** One build artifact runs everywhere (laptop, Docker, Kubernetes + RDS); only the environment changes (the 12-factor app principle). Secrets never live in the code.
- **Why Docker for local Postgres:** Everyone gets the same DB version as production (RDS Postgres 17), with no local install, and it's disposable (`docker compose down -v`).
- **Things seen in the startup log:** HikariCP connection pool started → Flyway created `flyway_schema_history` (how it tracks which migrations ran) → Tomcat on 8080. `Ctrl+C` triggered a **graceful shutdown**: in-flight requests finish first, which matters for zero-downtime deploys on Kubernetes.
- **Interview line:** *"Schema changes went through Flyway migrations reviewed in PRs. Hibernate was set to validate-only, and all environment-specific config came from environment variables, so the same image ran in dev and prod."*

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

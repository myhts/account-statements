# Stack card

Every pipeline stage and agent reads this file for the project's commands, pack and build mode. `/setup-project`
wrote it; edit it by hand whenever the project changes.

## Pack

- **Pack:** spring. The pipeline follows the Spring Boot app at the root. The React screen in `web/` is covered by
  `spring-web@kits`.
- **Plugins:** `pipeline@kits`, `spring@kits`, `spring-web@kits`
- **Review checklist:** `spring@kits: .claude/skills/spring-boot/review-checklist.md`. The `code-reviewer` standards
  axis reads it, together with `CODING_STANDARDS.md`.
- **Pack templates:** `spring@kits: .claude/skills/build-templates/` (Dockerfile, CI, Kustomize base and overlays,
  deploy workflow).
- A path written `<plugin>@kits: <path>` is inside that plugin's folder. `claude plugin list --json` gives the folder as
  `installPath`.

## Commands

`/setup-project` ran each command once. "not set up yet" means the project doesn't have it so far.

| Purpose | Command |
|---|---|
| Compile or typecheck (fast) | `./mvnw -q -DskipTests compile` · front end: `npm --prefix web run build` (`tsc -b`, then the Vite build) |
| One test file | `./mvnw -q test -Dtest=<TestClass>`, e.g. `-Dtest=AccountStatementsApplicationTests` |
| Full verify, including container tests | `./mvnw -B -ntp verify` (no container tests so far) |
| Lint and format check | front end: `npm --prefix web run lint` (oxlint) · Java: not set up yet |
| Module-boundary check | not set up yet |
| End-to-end tests | `npm --prefix e2e test` (Playwright, Chromium only, local only, not in CI). Starts the service and the Vite dev server itself, so ports 8080 and 5173 must be free. One-time setup: `npm --prefix web ci`, `npm --prefix e2e ci`, then `npx playwright install chromium` in `e2e/` |
| Run locally | `./mvnw spring-boot:run` (port 8080) · front end: `npm --prefix web run dev` (port 5173) |

## Migrations

- **Tool:** none yet (H2 in memory, schema from JPA)
- **Rule:** never edit an applied migration. Change schemas expand → migrate → contract, so the previous version still
  runs against the new schema and a rollback stays safe.

## Build mode

- **Default:** deliver
  - **learn:** the learner writes the code; Claude teaches and reviews.
  - **build-with-me:** the implementer writes one block of at most ~60 lines; the human checks it, answers 1–2
    questions and replies OK, CHANGE, MINE or WHY.
  - **deliver:** the implementer builds the whole ticket; the automated review loop runs before the PR.
- A ticket can override it: `/implement <ticket> deliver`.

## Review models

The model and effort each reviewer runs on in `/implement`'s automated review. `session` means whatever your session
is on, which is how every reviewer ran before this section existed.

| Reviewer | Model and effort |
|---|---|
| `code-reviewer` | sonnet, high |
| `blind-reviewer` | session |
| `security-reviewer` or `spring-security-reviewer` | session |
| `deploy-reviewer` | session |

- **What was measured** (2026-11-21, one fixture with 10 planted defects): `code-reviewer` on Sonnet at high effort
  scored the same as on Opus at high effort, for about a third less per review. It also wrote twice as many
  opinion-only findings. Every setting found all 10 defects, so the test can't show whether the bigger model finds
  harder ones. The other reviewers have not been measured.
- **`blind-reviewer`: move it off `session` only if you have to**, for example when reviews keep running into your
  plan's limit. It is the independent check on a risky change, it works without the project's checklists, and
  nothing has measured it on a smaller model.
- **To change a setting:** edit the table (`session`, or `<model>, <effort>` such as `sonnet, high` or
  `opus, medium`), or run `/pipeline:setup-project review-models` to be asked again with this note. For one review
  only, say it with the ticket: `/implement <ticket>, code-reviewer on session`.

## Protected paths

What Claude must not read in this repository: secrets, client data, personal data. Each entry is a rule in
`.claude/settings.json`, which is where it takes effect; this list records what was chosen and what it holds.

- `.env` in any folder: secrets (none yet).
- `.env.*` in any folder: secrets (none yet).

- **What a rule stops:** Claude's file tools (Read, Edit, Write, Grep, Glob) and shell commands that name the file,
  such as `cat`, in this session and in every agent it starts.
- **What it doesn't stop:** a shell command that reads files without naming them, such as `grep -r` or a script.
  Claude Code's sandbox closes that, from these same rules: `"sandbox": {"enabled": true}` in a settings file, on
  macOS, Linux and WSL2 (not on Windows itself). The kit leaves that choice to you, because it has a cost and a
  limit. Inside the sandbox the project's own commands can't read these files either. On a trial with a project of
  11 services (2026-12-04), Go, Gradle, Docker and GitHub commands all failed until their cache folders, package
  hosts and local ports were allowed and `docker` and `gh` were let out of the sandbox. A command let out runs with
  full access: `docker run -v` then read a protected file. For a real seal, run Claude in a container or virtual
  machine that doesn't hold the data.
- **What was measured** (2026-12-04, Claude Code 2.1.311 on macOS, a throwaway project with invented secrets, run
  by `kit-check/verify-protected-paths.sh`): the rules refused every read through the file tools and `cat`, from
  the session and from an agent it started. `grep -r` and a one-line script read every protected file. With the
  sandbox on, those were refused as well.
- **These are the project's defaults, not a guarantee.** Anyone who can edit `.claude/settings.json` can remove a
  rule. An organisation enforces its own list through Claude Code's managed settings, and under some of its policies
  the rules in this file aren't read at all. Real client data is safest kept out of the repository.
- **To add an entry:** run `/pipeline:setup-project protected-paths`. To remove one, delete its rule from
  `.claude/settings.json` and its line from this list.

## Pull requests

- **Base branch:** main
- **Budget:** about 400 changed lines, not counting lockfiles, generated code or snapshots. Over budget, `/implement`
  proposes a split; CI labels any larger PR `size/large`.
- **Checks not required:** none
  - Checks that PRs run but `main` leaves out on purpose, separated by commas. `/setup-project protect` makes every
    other check required, and `/next` names any that isn't yet.

## Deploy

- **Target:** not chosen yet: run /deploy
- **Registry:** not chosen yet
- **Cluster and namespaces:** not chosen yet
- **Overlays:** not chosen yet
- **Smoke e2e hosts:** not chosen yet

# Account statements

One screen and a small service. A client lists the providers they hold accounts with, uploads a statement for each
one, and submits the set once every statement is current.

- **Service:** Java 21, Spring Boot 4, H2 in memory. The code is in `src/`.
- **Screen:** React and TypeScript, built with Vite. The code is in `web/`.

The decisions, the trade-offs and what I would do with more time are in [NOTES.md](NOTES.md).

## Run it

You need Java 21 and Node 24.

```
./mvnw spring-boot:run
```

In a second terminal:

```
cd web
npm install
npm run dev
```

Open <http://localhost:5173>. The service answers on port 8080 and the screen forwards `/api` to it.

The data is in memory. Restart the service and it is back to the starting set: four accounts, two of them ready.

## Run the tests

| What is tested | Command | Tests |
|---|---|---|
| The statement rule, and the service through its API | `./mvnw verify` | 22 |
| The screen, with the server's replies faked | `npm test` in `web/`, after `npm install` there | 14 |
| The whole thing in a real browser | see below | 1 |

The browser test starts the service and the screen itself, so ports 8080 and 5173 must be free: stop anything you
started above first. Run these from the repository's root:

```
npm --prefix web ci
cd e2e
npm ci
npx playwright install chromium
npx playwright test
```

Add `--ui` to the last command to watch it step by step. In that window, run the test once and then close it: the
window keeps the service running, so a second run would start from the data the first one left.

## Where things are

| Path | What it holds |
|---|---|
| `src/main/java/com/example/accounts/statement/` | The two rules, in plain Java: the status of a statement, and whether the set can be submitted |
| `src/main/java/com/example/accounts/account/` and `provider/` | The data, the six API calls and the starting data |
| `web/src/` | The screen: `api.ts` (types and calls), `App.tsx`, `UploadForm.tsx`, `AddProviders.tsx` |
| `e2e/` | The browser test |

## How it was built

The spec is [issue #1](https://github.com/myhts/account-statements/issues/1). Each piece was a small ticket with its
own pull request, and each pull request carries its review record.

`CLAUDE.md`, `CODING_STANDARDS.md` and `docs/agents/` are the set-up files for the AI workflow. They hold no app code, and
you need none of them to run or test it.

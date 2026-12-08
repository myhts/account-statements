Never name the hiring company or quote the task's text in this repository, its issues or its pull requests.

## Agent skills

### Issue tracker

GitHub Issues for this repo, through the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

`ready-for-agent` marks tickets from `/to-tickets`.

### Domain docs

Single context: `GLOSSARY.md` and `docs/adr/` at the root. See `docs/agents/domain.md`.

## Pipeline

Stack, commands and build mode: `docs/agents/stack.md`. Choose the path by size:

- **Tiny change** (one idea, easy to redo): make it, then open a PR.
- **Anything bigger:** `/grill-with-docs` first, then `/to-spec` and `/to-tickets`.
- **Each ticket:** `/implement <ticket>`. **Each PR:** `/human-review <PR>`, then the human merges.
- **Between phases:** continue if the next phase needs this one's reasoning; otherwise clear, hand off, use a subagent
  or compact, in that order. End each phase by naming the next command, and whether to `/clear` first.

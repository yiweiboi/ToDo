## Language

- Use Chinese for all communication with the user, including questions, progress updates, and final replies, even if the user writes in another language.
- Write project documentation in English, including Markdown files and documents produced by skills, regardless of the language used in conversation or in the skill instructions.

## Git workflow

- Create temporary local branches from an up-to-date `main`.
  - For a spec, use `spec-<number>/<short-kebab-case-description>`
    and reuse the branch for all its child issues.
  - For standalone tasks, with or without a GitHub issue, use
    `task/<short-kebab-case-description>`.

- The agent may stage and commit on temporary branches without
  user approval. Stage only individual file paths or selected hunks.
  Bulk staging is prohibited, including `git add -A`, `git add --all`,
  `git add .`, `git add -u` without file paths, directory paths,
  wildcards, and `git commit -a`.

- Default to one independently verifiable commit per issue or
  standalone task. Keep a fix and its regression test together.
  Follow the [commit message format](docs/agents/git-workflow.md).

- Merge into `main` or push to a remote only when explicitly
  requested by the user. Do not prompt for approval proactively.

- Preserve individual commits when merging. Delete the temporary
  local branch after successfully pushing `main` with its changes.

## Agent skills

### Issue tracker

Issues and specs live in GitHub Issues for `yiweiboi/ToDo`. See `docs/agents/issue-tracker.md`.

### Triage labels

This repo uses the five default triage labels. See `docs/agents/triage-labels.md`.

### Domain docs

This repo uses a single-context layout. See `docs/agents/domain.md`.

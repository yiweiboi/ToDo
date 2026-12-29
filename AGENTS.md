## Language

- Use Chinese for all communication with the user, including questions, progress updates, and final replies, even if the user writes in another language.
- Write project documentation in English, including Markdown files and documents produced by skills, regardless of the language used in conversation or in the skill instructions.

## Git workflow

- Create a temporary local branch from an up-to-date `main` for each implementation issue. Name it `issue-<number>/<short-kebab-case-description>`, for example `issue-42/fix-overdue-status`.
- The agent may stage and commit on the temporary branch without asking for approval. Stage only individual file paths or selected hunks. Bulk staging is prohibited, including `git add -A`, `git add --all`, `git add .`, `git add -u` without file paths, directory paths, wildcards, and `git commit -a`.
- Keep each commit limited to the current issue, including when the index already contains staged changes. Make each commit independently verifiable and keep a fix with its regression test. Follow the [commit message format](docs/agents/git-workflow.md).
- Before merging into `main` or pushing to a remote, summarize the full branch changes, report checks and results, and identify gaps. Obtain the user's approval. One approval may cover both actions.
- Delete the temporary local branch after successfully pushing `main` with the issue changes.

## Agent skills

### Issue tracker

Issues and specs live in GitHub Issues for `yiweiboi/ToDo`. See `docs/agents/issue-tracker.md`.

### Triage labels

This repo uses the five default triage labels. See `docs/agents/triage-labels.md`.

### Domain docs

This repo uses a single-context layout. See `docs/agents/domain.md`.

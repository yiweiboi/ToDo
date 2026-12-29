# Commit message format

```text
<type>(<scope>): <imperative summary>

<why the change is needed>

Assisted-by: <tool name> <model version>
Co-authored-by: <human co-author name> <email>
Refs: #<issue number>
```

- **Subject.** Use one line in the imperative mood with no trailing period. Choose a type that describes the change, such as `fix` or `feat`, and a scope that names the affected area.
- **Body.** Explain why the change is needed in at most three lines. For a bug fix, state the root cause. For a new dependency or behavior change, explain the motivation.
- **`Assisted-by`.** Include this trailer when an AI tool assisted with the change. Use `unknown` if the model version is unavailable.
- **`Co-authored-by`.** Include this trailer only for a human co-author. Use the email address they approve, enclosed in angle brackets.
- **`Refs`.** Include this trailer when the commit relates to a GitHub issue.

## Example

```text
fix(tasks): mark overdue tasks correctly

Status calculation used today's date instead of the selected day.
Use the selected day so historical reviews show the correct status.

Assisted-by: Codex <model-version>
Refs: #42
```

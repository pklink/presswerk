---
name: user-story-creator
description: Create Presswerk feature and technical task issues when asked to create an issue, ticket, or story, including "Erstelle ein Issue" or "Erstelle ein Ticket". Draft first, publish after approval. Not for bugs or implementation.
---

# User Story Creator

- Repository: `pklink/presswerk`.
- Conversation: user's language. Title and body: English.
- Scope: single-user app; no invented features or implementation details.

## Workflow

1. Extract the scope and purpose. Clarify material gaps; distinguish features, technical tasks, and bugs.
2. For bugs, request reproduction steps, expected and actual behavior. Stop this workflow.
3. Choose the issue type and suitable labels. Draft a title without commit prefixes and use the body format for that type.
4. Use short, testable acceptance criteria. Include relevant regression coverage.
5. Show only the draft, labels, and type for approval. After corrections, show the revised draft. Publish only after explicit approval of the current draft; never in plan mode.
6. Verify labels: `gh label list --repo pklink/presswerk --limit 100`. Never create labels. Obtain approval for replacements if labels are missing.
7. Publish: `gh issue create --repo pklink/presswerk --title ... --body ... --label ...`. Safely quote literal approved text; include all approved labels.
8. Set the approved issue type via `gh api graphql`: query the repository's `issueTypes` and the created issue's node ID, then call `updateIssue` with `id` and `issueTypeId`. Verify the returned type. Types are separate from labels; do not create a label instead.
9. Return the issue URL only after creation and type assignment succeed. On failure, report the error and check for an existing issue before retrying; if only type assignment failed, retry it on the existing issue.

No code changes, assignees, milestones, or additional skills.

## Issue body

For `Feature`, use a user story:

```markdown
**As a** <user>,
**I want** <capability>,
**so that** <benefit>.

### Acceptance criteria
- [ ] <observable outcome>
- [ ] <observable outcome>
```

For `Task`, use one sentence for the purpose, then the same `### Acceptance criteria` checklist.

## Issue types

| Type | Use |
| --- | --- |
| `Feature` | New capabilities; default for user stories. |
| `Bug` | Defects; request reproduction details and stop as described above. |
| `Task` | Work that is neither a feature nor a bug. |

Verify the approved type exists before publishing. Never create types; ask for approval of a replacement if unavailable.

## Relevant labels

Repository snapshot; verify proposed labels before publishing.

| Label | Use |
| --- | --- |
| `accessibility` | Accessibility barriers. |
| `documentation` | Documentation requests. |
| `enhancement` | Feature requests; normal story label. |
| `good first issue` | Demonstrably small, newcomer-friendly scope; not merely a short request. |
| `help wanted` | Only when the user requests contributor help. |
| `migration` | Changes to existing data, schemas, or URLs that require migration or compatibility. |

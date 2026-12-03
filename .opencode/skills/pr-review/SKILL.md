---
name: pr-review
description: Use when reviewing a Presswerk pull request or asked to post review findings as a PR comment. Reviews the PR diff against the surrounding code, then posts each confirmed finding as a short GitHub comment with an introductory problem sentence, numbered repro steps, and impact. Do not use for whole-repo audits or local uncommitted changes.
---

# Review a Presswerk PR

Reviews a pull request and posts findings as GitHub PR comments via `gh`.

## Review

1. Read the review guidelines in the repository root `AGENTS.md` and apply them.
2. Read `gh pr view <N> --json title,body,files,headRefOid` and `gh pr diff <N>`.
3. Check out the PR branch, preferably in a separate worktree to preserve existing local work. Verify that `git rev-parse HEAD` matches `headRefOid` from step 2, and read the required files from that checkout. For Renovate branches, add the `stop-updating` label to the PR.
4. In the PR checkout, use `mise run setup` for local setup, then run `mise exec -- mix precommit`. For asset dependency changes, also run `mise exec -- mix assets.build`. Tests on another branch and GitHub CI status do not replace these local checks.
5. In the final response, report the tested PR commit, commands and results, and any checks that could not be completed.

## Comment format

One comment per finding. Post with `gh pr comment <N> --body ...`; update an existing comment with `gh api repos/pklink/presswerk/issues/comments/<id> -X PATCH -f body=...`.

Structure, in English:

- **Introductory sentence** describing the problem. No heading, no "Must fix" label, no verdict.
- File and function reference in backticks, e.g. `` `quick_update_status/2` in `lib/presswerk/preorders.ex` ``.
- **Repro:** numbered steps, each with its observable result. End with the wrong outcome, marked ❌.
- Why any safeguard that looks like it should catch this does not (one line).
- **Impact:** one sentence, what the user loses or sees.

Do not propose a fix. Do not add summary sections, checklists, or sign-offs.

Example shape (from PR #50):

> When the same preorder is open in two tabs, an outdated tab can silently undo a newer status change: `quick_update_status/2` in `lib/presswerk/preorders.ex` checks allowed transitions against the tab's stale copy, not the DB.
>
> **Repro**
>
> 1. Open the same preordered record in two tabs
> 2. Tab A: *Mark as received* → DB is `received`
> 3. Tab B: *Mark as shipped* → DB is back to `shipped` ❌
>
> `StaleEntryError` doesn't fire - the record still exists.
>
> **Impact:** an outdated tab can reopen a received record or overwrite a cancellation.

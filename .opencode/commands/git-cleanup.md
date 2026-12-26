---
description: Update main, clean up merged branches and worktrees, and report deletion eligibility
---

# Clean up Git branches and worktrees

Requested scope (if any): $ARGUMENTS

## Update main

1. Work in the current repository. Check `git status --porcelain`, including untracked files, and stop if there are changes or a Git operation is in progress. Do not stash or discard work.
2. Identify the remote tracked by local `main`. If that upstream is missing or does not track the remote's `main`, stop and report why. Only consider deleting remote branches from this remote. Skip remote deletions unless there is exactly one push destination and it is the same repository as the fetch destination.
3. Before switching or fetching, inspect all effective `remote.<remote>.fetch` refspecs. Stop and report any destination outside `refs/remotes/<remote>/`, or if the mappings cannot be verified. Negative refspecs and refspecs without a destination do not write refs. Disabling pruning alone does not prevent a fetch from overwriting refs.
4. Run `git switch --no-overwrite-ignore main`, then `git -c fetch.pruneTags=false -c "remote.${remote}.pruneTags=false" fetch --prune -- "$remote"`, substituting the verified remote name. The remote-specific setting takes precedence over `fetch.pruneTags`.
5. Verify that the fetched upstream ref matches the live remote `refs/heads/main` from `git ls-remote --heads -- "$remote" refs/heads/main`. Then run `git merge --ff-only --no-overwrite-ignore -- <fetched-commit-id>`, using that verified commit ID. Stop if any command or verification fails, or if local `main` and its fetched upstream do not both point to the verified commit after the merge.

## Verify candidates

- Inspect local branches and the actual heads on the selected remote. Verify remote tips against `git ls-remote --heads`; don't infer a deletion candidate from a stale or missing tracking ref. Record each candidate's full ref and current commit ID.
- Keep `main`, default and protected branches, branches reserved by repository instructions, and branches checked out in any worktree. Use `gh` to check for open pull requests and keep any branches involved. If branch ownership, eligibility, or any exclusion cannot be checked, skip the affected branch.
- A branch tip or worktree HEAD is eligible only if `git merge-base --is-ancestor <commit-id> refs/heads/main` succeeds for that exact commit.
- Use `git worktree list --porcelain -z` to inspect worktrees. Keep the primary and current worktrees, and skip locked, prunable, missing, or active worktrees. For each other worktree, record its absolute path, full HEAD commit ID, and branch ref or detached state.
- A worktree is eligible only if it belongs to this repository, no Git operation is in progress there, and `git -C <path> status --porcelain=v1 --untracked-files=all --ignored=matching --ignore-submodules=none` succeeds with no output. Check operation state for that worktree, including merge, rebase, cherry-pick, revert, bisect, and sequencer state. Skip the worktree if any check fails or cannot be verified.
- Check the worktree index with `git -C <path> ls-files -v -z --cached`. Skip the worktree if any record starts with a lowercase flag (`assume-unchanged`) or `S` (`skip-worktree`), or if the index cannot be checked. These flags can hide edits from `git status`.
- Verify that removing the worktree will not discard the only record of a commit in its `HEAD` reflog. For the `files` ref format (`git -C <path> rev-parse --show-ref-format`), locate the log with `git -C <path> rev-parse --path-format=absolute --git-path logs/HEAD`. Read both the old and new object IDs from every entry, ignoring all-zero IDs. For each distinct ID, require `git -C <path> for-each-ref --contains=<id> --count=1 --format='%(refname)' refs/heads refs/tags` to succeed and return a retained local branch or tag. Skip the worktree if any commit has no such ref or if the complete log cannot be verified.
- Report verified local branch candidates without deleting them. A request to run cleanup authorizes removing eligible worktrees and deleting verified remote branch candidates. Do not ask for confirmation. Respect any narrower scope requested by the user. If there are no candidates, skip removal and produce the report below.

## Remove verified worktrees and remote branches

- Before removing anything, confirm that the current worktree is still clean and on `main` and that local `main`, its fetched upstream, and the live remote `main` still point to the inspected commit. Stop if these checks fail. Recheck each candidate's exact tip and exclusions immediately before removing it. Skip changed candidates and do not add new ones during removal.
- For each eligible worktree, re-read `git worktree list --porcelain -z`, confirm the same path, HEAD, and branch or detached state, and repeat all worktree safety checks. Remove it with `git worktree remove -- <absolute-path>`. If Git refuses, report the reason and skip it. Never use `--force` or delete the directory directly. Keep its local branch.
- For each verified remote branch, use an explicit expected tip so Git rejects the deletion if the branch has moved: `git push --no-follow-tags --force-with-lease=refs/heads/<branch>:<verified-tip> <remote> :refs/heads/<branch>`. Do not bypass server protections.
- Leave the current worktree on `main` after a successful switch.

## Report deletion eligibility

Report every inspected local branch, live remote branch, and worktree in one Markdown table, even if nothing was removed. Use full refs (with remote name for remote branches), absolute worktree paths (with branch or detached state), and full commit IDs when available.

| Type | Ref or path | Inspected commit | Eligible for deletion? | Reason | Outcome |
| --- | --- | --- | --- | --- | --- |

Use **Yes**, **No**, or **Unverified** based on the latest checks and give the reason. Report what actually happened separately, including errors; eligible local branches are **Candidate only**. If the run stops early, say why and only report items already inspected.

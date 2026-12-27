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
- Require `git merge-base --is-ancestor <commit-id> refs/heads/main` to succeed for each exact branch tip or worktree HEAD. For local branch candidates only, allow one commit outside `main` if it is not a merge and all paths it changes (including both sides of any rename) are identical at the branch tip and `main`. A missing upstream alone is never sufficient.
- Use `git worktree list --porcelain -z` to inspect worktrees. Record each absolute path, full HEAD commit ID, and branch ref or detached state. Keep the primary and current worktrees and skip locked or active worktrees. Detached HEAD alone does not affect eligibility.
- For an existing worktree, use `git -C <path>` and require `status --porcelain=v1 --untracked-files=all --ignore-submodules=none` to produce no output. Skip existing paths marked `prunable`.
- For a missing path (including no symlink and an accessible parent), require Git to mark it `prunable` because its registered location no longer exists. Find the unique directory under `git rev-parse --path-format=absolute --git-path worktrees` whose `gitdir` points to `<path>/.git`. Use `git --git-dir=<admin-dir>` for its checks and require `diff --cached --quiet --no-ext-diff --ignore-submodules=none HEAD --` to succeed.
- In both cases, verify repository ownership (`rev-parse --path-format=absolute --git-common-dir`), the listed HEAD and branch or detached state, and that no merge, rebase, cherry-pick, revert, bisect, or sequencer operation is in progress. Require `ls-files -v -z --cached` to succeed with no lowercase (`assume-unchanged`) or `S` (`skip-worktree`) index flags. Skip any worktree whose checks fail or cannot be verified.
- With the Git invocation for that worktree, require the `files` ref format (`rev-parse --show-ref-format`) and locate the `HEAD` reflog with `rev-parse --path-format=absolute --git-path logs/HEAD`. Read both the old and new object IDs from every entry, ignoring all-zero IDs. For each distinct ID, require `for-each-ref --contains=<id> --count=1 --format='%(refname)' refs/heads refs/tags` to succeed. A retained local branch or tag satisfies the check for that ID.
- If no retained ref contains a reflog commit, allow it only for a verified stale registration and only if a commit in the verified `main` history has the same root tree ID. Compare tree IDs with replacement objects disabled. Report the matching commit and that the original history may be lost. Skip the worktree if any check fails or the full reflog cannot be verified.
- Leave verified local branch candidates for the confirmation after the report. A request to run cleanup authorizes removing eligible worktrees, including verified stale registrations, and deleting verified remote branch candidates without confirmation. Respect any narrower scope requested by the user. If there are no candidates, skip removal and produce the report below.

## Remove verified worktrees and remote branches

- Before removing anything, confirm that the current worktree is still clean and on `main` and that local `main`, its fetched upstream, and the live remote `main` still point to the inspected commit. Stop if these checks fail. Recheck each candidate's exact tip and exclusions immediately before removing it. Skip changed candidates and do not add new ones during removal.
- Re-read `git worktree list --porcelain -z` and repeat the applicable checks against the recorded worktree. Use `git worktree remove -- <absolute-path>` for both existing worktrees and stale registrations. If Git refuses, report the reason and skip it. Keep its local branch. Never use `--force`, delete directories directly, or run repository-wide `git worktree prune`. Report stale registrations as such.
- For each verified remote branch, use an explicit expected tip so Git rejects the deletion if the branch has moved: `git push --no-follow-tags --force-with-lease=refs/heads/<branch>:<verified-tip> <remote> :refs/heads/<branch>`. Do not bypass server protections.
- Leave the current worktree on `main` after a successful switch.

## Report deletion eligibility

Report inspected local branches, live remote branches, and worktrees in one Markdown table, even if nothing was removed. Omit local and remote branches whose full ref is `refs/heads/main` and worktrees with `refs/heads/main` checked out. Use full refs (with remote name for remote branches), absolute worktree paths (with branch or detached state), and full commit IDs when available.

| Type | Ref or path | Inspected commit | Eligible for deletion? | Reason | Outcome |
| --- | --- | --- | --- | --- | --- |

Use **Yes**, **No**, or **Unverified** based on the latest checks and give the reason. Report what actually happened separately, including errors; eligible local branches are **Candidate only**. If the run stops early, say why and only report items already inspected.

After a completed run, show the report and, if there are **Candidate only** branches, use the `question` tool to ask which, if any, to delete. Flag branches that qualify only under the one-commit exception: their original commit may become unreachable. On explicit confirmation, apply the removal rechecks above and delete only still-eligible confirmed branches with `git branch -D -- <branch>`. Report the results.

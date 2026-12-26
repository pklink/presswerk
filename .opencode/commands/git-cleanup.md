---
description: Update main and delete verified merged Git branches
---

# Clean up Git branches

Requested scope (if any): $ARGUMENTS

## Update main

1. Work in the current repository. Check `git status --porcelain`, including untracked files, and stop if there are changes or a Git operation is in progress. Do not stash or discard work.
2. Identify the remote tracked by local `main`. If that upstream is missing or does not track the remote's `main`, stop and report why. Only consider deleting remote branches from this remote. Skip remote deletions unless there is exactly one push destination and it is the same repository as the fetch destination.
3. Before switching or pulling, inspect all effective `remote.<remote>.fetch` refspecs. Stop and report any destination outside `refs/remotes/<remote>/`, or if the mappings cannot be verified. Negative refspecs and refspecs without a destination do not write refs. Disabling pruning alone does not prevent a fetch from overwriting refs.
4. Run `git switch main`, then `git -c fetch.pruneTags=false -c "remote.${remote}.pruneTags=false" pull --ff-only --prune` from the configured upstream, substituting the verified remote name. The remote-specific setting takes precedence over `fetch.pruneTags`. Stop if either command fails or if local `main` and its fetched upstream have different tips.

## Verify candidates

- Inspect local branches and the actual heads on the selected remote. Verify remote tips against `git ls-remote --heads`; don't infer a deletion candidate from a stale or missing tracking ref. Record each candidate's full ref and current commit ID.
- Keep `main`, default and protected branches, branches reserved by repository instructions, branches checked out in any worktree, and branches involved in open pull or merge requests. If branch ownership, eligibility, or any of these exclusions cannot be checked, skip the affected branch.
- Consider each tip independently. A tip is eligible if `git merge-base --is-ancestor <tip> refs/heads/main` succeeds. For squash merges, use verified hosting metadata: a merged PR or MR into this repository's `main`, the matching source repository and branch, an exact match between the recorded head at merge time and the candidate tip, and a resulting merge commit reachable from updated `main`. On GitHub, use `gh` to identify and inspect the PR. Skip the branch if any of this evidence is missing; a reused branch name, a closed PR, or a gone upstream is insufficient.
- A request to run cleanup authorizes deleting branches that pass these checks. Do not ask for confirmation. Respect any narrower scope requested by the user. If there are no candidates, report that and stop.

## Delete verified branches

- Before deleting, confirm that the worktree is still clean and on `main` and that local `main`, its fetched upstream, and the live remote `main` still point to the inspected commit. Stop if these checks fail. Recheck each candidate's exact tip and exclusions immediately before deleting it. Skip changed candidates and do not add new ones during deletion.
- For each verified local branch, use a separate `git update-ref --no-deref --stdin` transaction. Send `start`, `delete <full-ref> <verified-tip>`, and `prepare` on separate lines. Wait for `prepare: ok`; Git locks the ref and rejects a changed tip. Skip symbolic branch refs and never fall back to deletion by branch name.
- While the transaction is prepared, check the exact ref again with `git for-each-ref --format='%(refname)%09%(symref)%09%(worktreepath)' <full-ref>`. Only send `commit` if the exact ref is still a direct branch ref, its worktree path is empty, the worktree checks agree, and no worktree change is in progress. Otherwise send `abort`. If the transaction cannot stay open through this check, skip the branch. Leave branch configuration alone so a later recreation of the branch cannot lose its settings.
- For each verified remote branch, use an explicit expected tip so Git rejects the deletion if the branch has moved: `git push --no-follow-tags --force-with-lease=refs/heads/<branch>:<verified-tip> <remote> :refs/heads/<branch>`. Do not bypass server protections.
- Summarize local deletions, remote deletions (naming the remote), and relevant skips or failures with reasons. Leave the current worktree on `main` after a successful switch.

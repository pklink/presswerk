# Hotfix releases

Use `/implement <issue> hotfix <base-tag>` to develop and verify a fix on a published release. For example, `/implement 164 hotfix v0.10.0` uses `v0.10.0` as the base for `v0.10.1`. If the fix is already on `main`, backport only the fix and test and verify them on the release base.

```mermaid
gitGraph
    commit id: "Published release" tag: "vX.Y.Z"
    branch "fix/ISSUE-SLUG-hotfix-X.Y.Z"
    checkout main
    commit id: "Unreleased work"
    checkout "fix/ISSUE-SLUG-hotfix-X.Y.Z"
    commit id: "Fix and test"
    commit id: "Update changelog"
    commit id: "Set release version" tag: "vX.Y.(Z+1)"
    branch "fix/ISSUE-SLUG"
    commit id: "Set development version"
    checkout main
    merge "fix/ISSUE-SLUG" id: "Merge fix PR"
```

## Release checklist

1. **Check the base.**
   - Use the latest published tag in the release line. Check that the next patch tag is free locally and remotely.
   - Stop if the [publish workflow](../.github/workflows/docker-ghcr.yml) would move either GHCR `latest` tag to an older version. `--latest=false` only affects GitHub Releases.
2. **Get release approval.**
   - Show the diff against the base tag, next version, changelog entry, and release notes. Get approval to prepare and publish before making release commits.
   - In the upgrade notes, pin `PRESSWERK_VERSION=vX.Y.Z` and keep the existing Compose project and database volume.
3. **Prepare locally.**
   - Start with a clean worktree on the verified hotfix branch. Commit `CHANGELOG.md`, then create and switch to `fix/ISSUE-SLUG`.
   - Run `mise run release -- patch` to create the release commit, local tag, and next `-dev` commit.
   - Switch back to the hotfix branch and run `git merge --ff-only <new-tag>`. Check the tag's diff against the base: fix, test, and release metadata only. On the tag, run `mise run check` and `mise run browser`.
4. **Open and merge the PR.**
   - Fetch `origin` and review the diff and commits against `origin/main`, including any inherited release commits.
   - If needed, merge `origin/main` into `fix/ISSUE-SLUG`. Keep newer changelog entries and any newer version on `main`.
   - Follow `implement-issue` for approval to push the PR branch and open or update the PR. After checks pass, a maintainer merges with a **merge commit** (no squash or rebase).
5. **Publish.**
   - Fetch `origin`. Require `git merge-base --is-ancestor <new-tag> origin/main` to succeed.
   - Push only the tag with `git push origin refs/tags/<new-tag>`. Wait for both GHCR image jobs to pass.
   - Run `gh release create <new-tag> --repo pklink/presswerk --verify-tag --title <new-tag> --notes-file release-notes.md`. Verify with `gh release view`.
   - If a step fails, resume there without moving the tag or repeating the version bump.

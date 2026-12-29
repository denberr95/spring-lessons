---
name: update-precommit-hooks
description: Update pre-commit hook revisions to their latest available versions, verify Python compatibility for Python-based hooks against the Python that runs pre-commit, revert any incompatible updates to the highest compatible revision, and smoke-test the result. Use this skill whenever the user asks about pre-commit hook updates, hook maintenance, or keeping the pre-commit configuration current.
---

# Update pre-commit hooks

Update all hook revisions in `.pre-commit-config.yaml` to their latest available versions, enforcing compatibility with the Python that runs pre-commit for Python-based hooks.

## Procedure

### 1. Detect the environment

pre-commit installs the Python hooks with the Python that runs pre-commit itself, not with the system `python3`. On macOS the system `python3` comes from the Xcode Command Line Tools, is 3.9 and cannot be upgraded, so pre-commit should be installed with a newer Python (see `docs/SETUP.md#install-the-tools`). Run:

```bash
pre-commit --version
PRE_COMMIT_PYTHON="$(head -1 "$(command -v pre-commit)" | sed 's/^#!//')"
"$PRE_COMMIT_PYTHON" --version
python3 --version
```

Record the version of the Python that runs pre-commit (e.g. `3.12.14`). This version is the hard ceiling for any Python-based hook. The system `python3` matters only when it is the one that runs pre-commit.

The current hook revisions need Python 3.10 or later (yamllint 1.38+, sqlfluff 4.2+). If pre-commit runs on an older Python, tell the user to reinstall it as described in `docs/SETUP.md` instead of downgrading the hooks.

### 2. Run autoupdate

```bash
pre-commit autoupdate 2>&1
```

`pre-commit autoupdate` modifies `.pre-commit-config.yaml` in place. Note every repo whose `rev` changed (e.g. `v1.37.1 -> v1.38.0`).

### 3. Classify each updated hook by runtime

For every updated repo, determine whether its hook runs in a Python environment:

| Runtime | How to identify | Compatibility check needed? |
| --- | --- | --- |
| Python | repo on PyPI (yamllint, sqlfluff, …) | **Yes** |
| Node.js | `language: node` or npm-based CLI (markdownlint-cli) | No |
| System / Podman | `language: system`, entry uses `podman run` | No |
| Go binary | `language: golang` | No |

A repo is Python-based when its hook installs a PyPI package. Common examples in this project: `yamllint`, `sqlfluff`, `conventional-pre-commit`, `pre-commit-hooks`.

### 4. Verify Python compatibility for Python-based hooks

For each updated Python-based hook, map the GitHub repo to its PyPI package name and resolve the new version for the Python recorded in step 1. `uv pip compile` resolves without installing anything; a pre-commit installed with uv has no `pip` in its environment, so do not use `"$PRE_COMMIT_PYTHON" -m pip`:

```bash
echo "<package>==<new-version>" | uv pip compile - --python-version <version> --quiet --no-header --no-annotate 2>&1
```

**Compatible** → the output is `<package>==<new-version>`: keep the updated rev.

**Incompatible** (the output says that the package depends on a higher `Python>=`) → find the highest version that resolves:

```bash
echo "<package>" | uv pip compile - --python-version <version> --quiet --no-header --no-annotate 2>&1 | grep -i "^<package>=="
```

Set `rev` in `.pre-commit-config.yaml` to that version, with the tag format of the repo (e.g. `v1.37.1` for yamllint, `4.1.0` for sqlfluff).

If `uv` is not installed, use the `pip` of a virtual environment created with the same Python version: `pip install --dry-run --no-deps <package>==<new-version>`. Never install packages globally.

### 5. Apply corrections

Edit `.pre-commit-config.yaml` to pin incompatible hooks to their highest compatible rev. Keep all non-Python hook updates as-is.

For System / Podman hooks the `rev` does not choose the version that runs: the image tag in `entry` does. Set that tag to the same version as the new `rev` (e.g. `ghcr.io/hadolint/hadolint:v2.17.0`) and check that it exists:

```bash
podman manifest inspect <image>:<tag> > /dev/null && echo found
```

### 6. Smoke-test

Stage the config file and run the fastest Python-based hook (typically `yamllint`) to confirm the updated environment installs correctly:

```bash
git add .pre-commit-config.yaml
pre-commit run --hook-stage pre-commit yamllint 2>&1| tail -10
```

If the hook passes, the environment is healthy. If it fails with a Python version error, repeat
step 4 for that hook.

`sqlfluff-fix` rewrites the SQL files it does not accept. To test a new sqlfluff version on every file, first check that `git status --short -- '*.sql'` is empty, then run `pre-commit run sqlfluff-fix --all-files` and look at `git status`. Restore every file it changed with `git checkout -- <file>`: an applied Flyway migration must never change, because Flyway would reject its new checksum. Report every file it changed: `V10__remove_channel_postman.sql`, which sqlfluff would rewrite, is excluded from the hook in `.pre-commit-config.yaml`.

### 7. Report

Present a summary table:

```text
| Hook                   | Previous | Updated to | Status                         |
|------------------------|----------|------------|--------------------------------|
| markdownlint-cli       | v0.49.0  | v0.49.1    | ✅ updated (Node.js)           |
| yamllint               | v1.37.1  | v1.38.0    | ✅ updated (Python 3.12)       |
| hadolint               | v2.14.0  | v2.15.1    | ✅ updated (Podman)            |
| sqlfluff               | 4.1.0    | 4.1.0      | ⚠ kept — 4.2+ requires Py≥3.10 |
```

For any hook pinned below the true latest, add a note explaining which Python version would unlock the update (e.g. "reinstall pre-commit with Python ≥3.10, as in docs/SETUP.md, to use sqlfluff 4.3.0").

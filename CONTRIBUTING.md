# Contributing to Rytli

Rytli currently contains planning documents and repository tooling. There is no
application to build or run yet. Keep implementation work tied to the current
maintainer request and the documented product scope.

## Language and commits

Write commits, technical documentation, identifiers, and pull request descriptions
in English. Preserve Polish UI examples where they explain the intended experience.

Use [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/):

```text
<type>[optional scope][optional !]: <description>

[optional body]

[optional footers]
```

Examples for this project:

```text
docs(product): clarify independent wishlist affordability
feat(tasks): save quick capture locally before synchronization
fix(rhythms): prevent duplicate events when retrying completion
perf(android): reduce quick capture startup time
chore(repo): maintain repository tooling
```

Use an imperative description, lowercase type, and a concise subject, preferably
within 72 characters. Add a body when the reason, behavior, or tradeoff needs
explanation. Mark incompatible changes with `!` or a `BREAKING CHANGE:` footer.
Do not label documentation or unfinished scaffolding as a delivered app feature.

GitHub requires a descriptive commit message; it does not mandate Conventional
Commits. Conventional Commits is the convention selected for this repository.
See [GitHub's commit documentation](https://docs.github.com/en/pull-requests/reference/commits).

## Change workflow

- Make focused commits that each explain one coherent change.
- Inspect the diff and working tree before staging; stage explicit paths.
- Follow the maintainer's requested branch and PR workflow. Do not force-push or
  rewrite published history without explicit instruction.
- Update affected requirements, decisions, and acceptance criteria with behavior changes.
- Distinguish implemented behavior from plans and unverified integration assumptions.
- Report what was checked and what still requires a real device or live service.

## Current checks

From the repository root:

```sh
python3 scripts/check_docs.py
git diff --check
```

The first command checks local Markdown file links. It does not validate external
URLs or Markdown heading fragments. CI runs these checks using read-only repository
permissions. Application checks will be added with the corresponding application code.

## Public repository hygiene

Use synthetic examples. Never commit live account balances, bank transactions,
Steam identifiers, private hostnames, account exports, tokens, screenshots of
personal data, database files, signing keys, or backup archives. Inspect files
before publishing; `.gitignore` does not protect already tracked files.

Keep examples of configuration safe and credential-free. Report a vulnerability
privately through an available GitHub private reporting channel; do not open a
public issue containing credentials or personal data.

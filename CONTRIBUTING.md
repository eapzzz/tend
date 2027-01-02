# Contributing to Tend

Tend is a Kotlin monorepo: `core` (shared domain logic), `server` (Ktor + SQLite),
and `android` (Compose app). Keep work tied to the roadmap and documented scope.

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

## Versions

Tend follows [Semantic Versioning 2.0.0](https://semver.org). A number belongs to a release, never to a commit,
a build or a day of work; changes gather on `main` until the owner asks for a release.

What the numbers promise, Tend's "public API", is everything somebody else's phone or machine relies on:

- data on the phone and files with a copy of it open in every later version;
- the phone, the browser and the server of one MAJOR version sync with each other (`/api`);
- the server's `TEND_*` settings and its data folder keep working after an update;
- links into the app (`mini/…`), widgets and tiles already on a home screen;
- the oldest supported Android (12) and the signing key.

| Raise | When | Commit |
| --- | --- | --- |
| MAJOR | one of these breaks, or somebody has to do something by hand | `feat!:`, `fix!:` or `BREAKING CHANGE:` |
| MINOR | something new, or something marked to go away later | `feat:` |
| PATCH | only repairs | `fix:`, `perf:` |

Nothing else alone makes a release. Something that will go away is first announced in a MINOR version.
`scripts/version.py` counts the number from the commits since the last release, and `android/publish.sh` uses it,
so a commit's type and its `!` decide. A published version is never changed or published again: a mistake gets the next number.
Trials are `1.2.0-rc.1`, `-rc.2` and so on. Builds that were not released call themselves `0.0.0-dev`.
Tags are `v1.2.0`. Versions up to 0.15 came before this rule and have no tags.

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
./gradlew test
python3 scripts/check_docs.py
python3 scripts/version.py --test
git diff --check
```

`./gradlew test` runs the core and server unit tests. `check_docs.py` checks local Markdown file links. It does not validate external
URLs or Markdown heading fragments. CI runs these checks using read-only repository
permissions.

## Public repository hygiene

Use synthetic examples. Never commit live account balances, bank transactions,
Steam identifiers, private hostnames, account exports, tokens, screenshots of
personal data, database files, signing keys, or backup archives. Inspect files
before publishing; `.gitignore` does not protect already tracked files.

Keep examples of configuration safe and credential-free. Report a vulnerability
privately through an available GitHub private reporting channel; do not open a
public issue containing credentials or personal data.

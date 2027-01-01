# Self-hosting

Target: the owner's existing Docker Compose homelab (managed with Dockge, possibly
Portainer later). Keep real hostnames, tokens, and paths out of this public repo;
[`compose.yaml`](../../compose.yaml) in the repository root is the stack: clone the
repository as the stack directory and add `.env` (see [`.env.example`](../../.env.example)).

## Shape

- One stack, one container: `tend` (Ktor server + built web app).
- Data: a single SQLite database in a bind-mounted app-data directory.
- No published ports. The container joins the host's shared reverse-proxy network;
  the reverse proxy routes the Tend hostname to `tend:8080`, and the existing
  Cloudflare Tunnel reaches the reverse proxy.
- Sure is read over the internal Docker network, not over the internet.

## Cloudflare Access

1. Create an Access application for the Tend hostname.
2. Policy "owner": allow the owner's Google identity (browser).
3. Policy "phone": Service Auth with a dedicated service token (APK).
4. Give the container the team domain and the application audience tag
   (`TEND_ACCESS_TEAM_DOMAIN`, `TEND_ACCESS_AUD`). The server verifies the
   `Cf-Access-Jwt-Assertion` header and rejects requests without a valid token.
5. In the app: Settings → Server → URL, service-token client ID and secret.

## Configuration

Environment variables (live values in the host's `.env`, never in Git):

| Variable | Purpose |
| --- | --- |
| `TEND_DB_PATH` | SQLite file path inside the container (default `/data/tend.db`). |
| `TEND_ACCESS_TEAM_DOMAIN` / `TEND_ACCESS_AUD` | Cloudflare Access JWT verification. |
| `TEND_DEV_NO_AUTH` | `true` only for local development. |
| `TEND_SURE_URL` / `TEND_SURE_API_KEY` / `TEND_SURE_ACCOUNT_ID` | Sure balance (optional). |
| `TEND_HA_URL` / `TEND_HA_TOKEN` | Home Assistant address and a long-lived token for `GET /api/day` (optional). Tend only reads, but Home Assistant tokens have no read-only scope: create the token for a separate non-admin user. |
| `TEND_HA_TIMETABLE` / `TEND_HA_AGENDA` / `TEND_HA_WAKE` | Entity names of the lesson calendar, the test calendar and the wake-up plan sensor; leave one empty to skip it. |
| `TEND_STEAM_API_KEY` / `TEND_STEAM_ID` | Steam enrichment (optional, planned for M5). |
| `TEND_FCM_CREDENTIALS` | Path to a Firebase service-account file (optional, planned for M4). |

Avoid logging task text, financial payloads, or tokens.

## Web app

The image contains it and serves it at `/`; the page, its data and `/api` share one hostname and one
Access application. Two things to know:

- `GET /api/events` is a response that stays open, with a sign of life every 25 seconds. A reverse proxy must
  not buffer or compress `text/event-stream`. Without it the page still syncs, only later.
- The server fetches shop pages and Steam's search for the browser (`/api/preview`, `/api/steam`), so it
  needs outgoing HTTPS. It refuses private and local addresses.

`TEND_WEB_DIR` points at the built files; the image sets it up by itself.

## Cash machines

Nothing to configure, and the phone manages without a server too; then it loads the lists itself. The server creates `cash.db` next to `tend.db` when the phone first
opens Wpłatomaty; it holds public data only (machines, footpaths, plans of malls), is not in the backups and can be deleted, after
which it fills itself again in under a minute (checking the positions takes some ten
minutes more, in the background). It needs outgoing HTTPS to the hosts listed in
[integrations](../engineering/integrations.md#cash-deposit-machines). To correct a bank rule
or fee without a new image, put a `cash-rules.json` with a higher `version` in the same
directory; the format is that of `core/src/jvmMain/resources/cash-rules.json`.

## Backup and restore

- Nightly at 04:00 the server itself writes a consistent SQLite copy
  (`VACUUM INTO`) to `backups/tend-YYYY-MM-DD.db` next to the database and keeps
  the newest 14. No host timer is needed.
- Off-host copy of those files (destination still open, decision O07).
- Restore: stop the container, put the backup file at `TEND_DB_PATH`, start it.
  Phones keep their dirty records and push them again; pulled data reconciles by
  `seq`. Prove a restore on a scratch container before relying on Tend alone.
- Owner export: `GET /api/export` returns all records as JSON.

## Updates

Build the image from a checkout on the host (`docker compose build && docker compose
up -d`), or pull a published image once CI publishes one. The image runs as a
non-root user (UID 10001), so the bind-mounted data directory must be writable by it.

## Android distribution

Application ID `io.github.eapzzz.tend`. Sign release builds with a private keystore
that is backed up separately and never committed. Debug builds are for development
only; the same signing key must be kept for updates to preserve app data.

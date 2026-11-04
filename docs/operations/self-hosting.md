# Self-hosting plan

Status: planning only. No host was accessed or changed during repository bootstrap.
Do not copy unrelated homelab details or credentials into this public repository.

## Deployment prerequisites

Before creating a real deployment, discover the available host, domain/DNS,
reverse proxy, container management, identity setup, backup destination, and
installed Sure version. The owner's required outcome is external access without
a VPN, with private authenticated data.

Recommended initial shape: one API service, PostgreSQL on a private container
network, persistent volumes, and an HTTPS reverse proxy. Add attachment storage
only when a feature needs it. Keep database ports and administration endpoints
off the public interface. Do not introduce a cluster for a single-user application.

## Configuration and secrets

- Store live environment configuration outside Git; commit only sanitized templates.
- Keep Sure/Steam credentials and push-provider secrets on the server.
- Disable public registration for the initial installation; document account
  bootstrap and recovery before enabling external access.
- Establish session expiry and device revocation for browser and APK access.
- Avoid logging task text, private activity history, tokens, or financial payloads
  by default. Record operational failures with minimal necessary context.

No domain, IP, account ID, password, or deployment path is prescribed here. Runtime
details should be documented privately when the actual environment is selected.

## Backup and recovery

Back up PostgreSQL and any later attachments, required configuration, and secrets
with encryption and a copy outside the primary homelab host. Define retention and
restoration steps. Prove restoration to a clean instance before relying on the app
as the sole copy of personal organization data.

Treat phone/server synchronization as distinct from backup. Deletions can synchronize
correctly while still needing recovery from a backup. Define a safe restore/resync
strategy that accounts for existing client outboxes and tombstones.

Provide an owner-readable export format for tasks, rhythm events, purchase goals,
and personal game statuses. Preserve timestamps and relationships. Integration
credentials do not belong in an ordinary data export.

## Android distribution

Choose a stable application ID before the first durable installation; a possible
namespace is `io.github.eapzzz.rytli`, pending validation. Choose APK delivery and
update handling for the owner before declaring the client ready for daily use.

Keep the signing keystore and passwords private, encrypted, and backed up separately.
Upgrades must retain the application identity and signing identity so existing data
and scheduled behavior survive. Never publish a signing key or use a debug build
as the long-term distribution process.

## Deployment acceptance

Verify HTTPS and authenticated access from outside the home without VPN; ensure
unauthenticated personal-data requests fail. Check a real browser-to-phone edit,
service restart with pending client edits, recovery after a temporary outage, and
the selected remote-update mechanism. Record actual backup/restore evidence.

Local reminders for already known tasks should remain useful during a service
outage; newly created remote tasks still require connectivity to reach the phone.

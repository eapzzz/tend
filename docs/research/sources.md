# Research sources and verification limits

Research date: **2026-11-04**. Consult official sources again when choosing versions
or implementing platform-dependent behavior. Upstream documentation is not evidence
of the owner's installed service or phone behavior.

## Android

- [Offline-first architecture](https://developer.android.com/topic/architecture/data-layer/offline-first):
  supports the local persistence and synchronization design direction.
- [Material Design 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3):
  native design-system foundation.
- [Compose Material 3 release notes](https://developer.android.com/jetpack/androidx/releases/compose-material3):
  Expressive/floating-toolbar evolution; inspect stability before selecting APIs.
- [Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles):
  platform surface for the top pull-down panel; distinct from home-screen widgets.
- [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms):
  reminder API and exact/inexact scheduling constraints.
- [Notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission):
  notification authorization is separate from recording reminder intent.

No Pixel model, OS build, notification permission, alarm behavior, widget, tile,
or application performance was verified on an actual device. Android 17 is the
owner's reported environment.

## Sure

- [Upstream Sure repository](https://github.com/we-promise/sure).
- [OpenAPI specification](https://github.com/we-promise/sure/blob/main/docs/api/openapi.yaml):
  current upstream account/balance resources and authentication definitions.
- [Transaction API documentation](https://github.com/we-promise/sure/blob/main/docs/api/transactions.md):
  additional context; transaction writes are outside the Rytli initial integration.

The owner's installed version, selected account, response fields, data freshness,
credentials, and read-only behavior have not been checked. No balances or bank
records were accessed.

## Steam

- [IPlayerService](https://partner.steamgames.com/doc/webapi/IPlayerService): owned
  games and related player data.
- [ISteamUserStats](https://partner.steamgames.com/doc/webapi/ISteamUserStats):
  achievements and available game statistics.

No profile or credential was connected. The design inference is that a general
backlog can show playtime and achievements, while universal story completion
cannot be promised from those values. Availability must be checked per profile/game.

## HowLongToBeat

- [HowLongToBeat](https://howlongtobeat.com): desired data source; the research
  browser could not inspect its content because of its access policy.
- [Community Python wrapper](https://github.com/ScrappyCocco/HowLongToBeat-PythonAPI):
  evidence of a community integration approach, not an official service contract.

No official public API contract, current access permission, or stable automatic
integration was verified. Inspect current conditions before implementation. Keep
manual/source-link support and separate desired capability from delivered capability.

## Git and licensing

- [GitHub commit documentation](https://docs.github.com/en/pull-requests/reference/commits):
  descriptive commit messages and history.
- [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/):
  the repository-selected English message convention, not a mandatory GitHub format.
- [GitHub MIT license template](https://api.github.com/licenses/mit): source of the
  standard license text used for the repository.
- [Official checkout action](https://github.com/actions/checkout): the docs workflow
  pins the official `v4` tag's resolved commit at bootstrap time.

Repository name availability was checked for the selected owner before creation.
That check does not constitute trademark or app-store-name clearance.

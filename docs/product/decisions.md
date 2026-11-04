# Decision register

Date: **2026-11-04**. Source: the owner's project brainstorming and repository
bootstrap request. Entries are paraphrased; examples elsewhere are synthetic.

## Confirmed by the owner

| ID | Decision | Consequence |
| --- | --- | --- |
| C01 | Replace Todoist; manually recreate existing tasks. | No initial Todoist sync or import pipeline. |
| C02 | Native APK and a browser companion. | Native Android integration and a deliberate desktop web layout. |
| C03 | Access outside the home without VPN. | Authenticated HTTPS service; offline phone operations still work. |
| C04 | One person initially. | No sharing or multi-user product scope. |
| C05 | Material Design 3 is a central requirement; restrained Expressive styling. | UI and UX need dedicated design work and interaction validation. |
| C06 | Floating bottom capsule, animation, and interactivity matter greatly. | Navigation geometry and motion are designed, not an afterthought. |
| C07 | Dark theme, not necessarily pure black. | Dark graphite is the default direction. |
| C08 | Detailed visual decisions are delegated to the designer. | Choose a coherent direction without repeatedly requesting references. |
| C09 | Very fast capture, task organization, priorities, subtasks, deadlines, native reminders, and Android shortcuts/widgets. | Task capture and native behavior are core work packages. |
| C10 | Both long-term plans and quick everyday tasks. | No mandatory dates; support Inbox, Today, and longer-term organization. |
| C11 | Wishlist is for larger desired purchases. | No initial grocery-list module. |
| C12 | Money stays in one account; use its balance to fill purchase progress. | Compare each price independently with that balance. |
| C13 | Start simple: no expenditure planning or advanced money allocation. | No buckets, protected reserve, percentage splits, or priority funding engine. |
| C14 | Track single occurrences and intervals. | Event history is the basis for elapsed time and frequency. |
| C15 | Rhythm reminders are optional. | Off by default; each tracker can enable them separately. |
| C16 | Games include Steam progress information and desired HLTB integration. | Use available stats honestly; investigate HLTB before promising automation. |
| C17 | Homelab stores shared data; browser editing matters. | Synchronization, backups, and cross-client behavior are first-class concerns. |
| C18 | Public GitHub repository and local project checkout. | Publish code/plans, keep runtime data and secrets private. |
| C19 | Create and document the foundation now; implementation comes later. | No application scaffolding, deployment, or live integration during bootstrap. |
| C20 | Commit properly in English. | Use focused English Conventional Commits. |

The owner explicitly invited creative feature suggestions. That invitation permits
an idea bank; it does not turn every suggestion into a required v1 feature.

## Selected starting defaults

These choices make the plan concrete and remain revisable with documented evidence.

| ID | Default | Rationale |
| --- | --- | --- |
| D01 | Project name: Rytli; repository slug: `rytli`. | Short name suggesting everyday rhythm. Not a trademark clearance claim. |
| D02 | Four primary tabs: Tasks, Rhythms, Wishlist, Games. | Direct access with enough space in the floating capsule. |
| D03 | Today is inside Tasks; Inbox captures unorganized thoughts. | Avoid redundant top-level destinations. |
| D04 | Graphite surfaces with a restrained sage accent. | Fits the owner's dark-theme preference without a pure-black default. |
| D05 | Polish-first UI; English repository documentation with a Polish brief. | Owner's language and a readable public technical project. |
| D06 | Kotlin/Compose and Room on Android. | Native Material and platform integration with local persistence. |
| D07 | React/TypeScript web, Fastify/TypeScript API, PostgreSQL. | Recommended initial implementation stack; pin versions later. |
| D08 | HTTP API contract and durable synchronization operations. | Android and web share semantics, not UI implementation. |
| D09 | MIT license. | Simple public project licensing selected during repository bootstrap. |
| D10 | Linked rhythm tasks and optional next steps for long-term plans. | Useful bridges between the owner's two task styles. |

## Superseded during brainstorming

- Savings buckets, protected reserves, sequential funding, and percentage-based
  allocations were explored and then explicitly simplified away by C12-C13.
- A five-tab layout and a separate overview dashboard were explored. D02-D03 are
  the current design starting point, not a previously approved owner layout.
- A full habit system with quantities, duration targets, or daily streaks is not
  needed for the initial event-based trackers.
- Todoist synchronization was considered before the owner chose replacement.

## Open decisions and when they matter

| ID | Question | Resolve before |
| --- | --- | --- |
| O01 | Exact Pixel model, OS build, minimum Android version, and distribution method. | Platform baseline and first install. |
| O02 | Public domain, host resources, reverse proxy, and existing authentication provider. | Homelab deployment design. |
| O03 | Authentication implementation and session lifecycle. | Real cross-device synchronization. |
| O04 | Push transport for prompt desktop-to-phone update hints. | Reliable remote reminder scheduling. |
| O05 | Installed Sure version, readable API, selected account, and balance freshness metadata. | Live balance integration. |
| O06 | Steam profile visibility, usable API credentials, and available game data. | Live Steam integration. |
| O07 | Permitted, maintainable HLTB data access and matching. | Automatic HLTB enrichment. |
| O08 | Detailed recurrence rules, date-only deadline boundary, and correction/conflict UX. | Recurrence and sync implementation. |
| O09 | Exact visual tokens, density variants, motion timings, and capsule behavior. | First production UI slice. |

None of these questions blocks the documentation foundation. Ask only when an
answer is needed for the next work package and cannot be discovered safely.

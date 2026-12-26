# Security policy

Tuckshop Books is an offline bookkeeping app. It holds one shop's sales, expenses,
customer names, phones and debts, plus a 4-digit access PIN. That is the whole
asset list — which makes the threat model short and worth stating plainly.

## What the app protects, and what it does not

| Property | Status |
| --- | --- |
| No network access | The Android manifest declares **no permissions**, so the app cannot open a socket, request `INTERNET`, or read location. |
| No accounts or telemetry | There is no login, no Firebase project at runtime (the Gradle plugin is present but the dependency is commented out), no analytics, no ads. |
| PIN storage | PBKDF2 (SHA-256, SHA-1 on API 24–25), 120,000 iterations, per-PIN random salt, algorithm and iteration count stored alongside the hash. Set before 1.1.0? The weaker legacy hash keeps working and is upgraded on the next successful unlock. |
| Guessing resistance | Four free attempts, then persisted escalating lockouts (30s, 1m, 2m, 4m, 5m). Counters survive force-quit. Disabling the lock requires the current PIN. |
| Database encryption | **Not encrypted at rest.** The PIN is a convenience lock, not disk encryption. Anyone with the unlocked device, root access, or an ADB backup path can read `tuckshop_books.db`. |
| Android cloud backup | **Enabled** (`android:allowBackup="true"`), so the unencrypted database may be copied into the owner's Google backup. Treat this as an open product decision — see [`ROADMAP.md`](ROADMAP.md). |
| Exported backups | Plain JSON, written wherever the owner chooses via the system file picker. Not encrypted, not signed. Anyone who has the file has the books. |
| Signing keys | `*.jks`, `*.keystore` and `key.properties` are git-ignored; the release keystore default path is inside the repository, which is why that rule exists. |

**Do not** use this app as the only record of a business that depends on credit you
cannot afford to lose. The JSON export exists for exactly that reason.

## Reporting a vulnerability

Private vulnerability reporting is **not currently enabled** on this repository, so
please do not post exploit details in a public issue.

1. Open an issue titled `Security contact request` with **no technical detail** —
   just say you have a security report and how you would prefer to be contacted.
2. The maintainer replies with a private channel, and the details go there.

Include, when you can: the app version (the release tag, or Android's app-info screen),
the Android version and device, the steps, and the impact in one sentence — "a customer
can read another customer's balance", not "IDOR".

Expect an acknowledgement within about a week; this is a spare-time project, not a
vendor with an on-call rotation. Please give a fix a reasonable window before
publishing.

## Scope

In scope:

- reading or modifying books without the PIN (including lock-screen bypasses,
  backup/restore abuse, and PIN lockout bypasses),
- corruption or silent loss of financial data,
- money handling that lets a shop under-report revenue or over-report debt,
- anything in the shipped APK or the build scripts that could exfiltrate data.

Out of scope (by design, see the table above):

- an attacker with an unlocked, rooted device reading the unencrypted database,
- plaintext JSON backups the owner copied somewhere public,
- Android's own cloud backup copying the database,
- the PIN being 4 digits — that is the product's usability choice, and it is why
  the lockout and PBKDF2 work matter.

## Supported versions

Fixes land on `main` and ship in the next tagged release. Only the latest release is
supported; there are no backports, because there is one app and one ledger.

| Version | Supported |
| --- | --- |
| 1.1.x | yes |
| < 1.1 | no — upgrade; the PIN hash is migrated automatically |

## Note on dependencies

The build pins AndroidX, Kotlin, Room, Moshi and Compose versions in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml). Dependabot is not
configured, so dependency updates are manual: check the file, run the unit tests,
and record the bump in `CHANGELOG.md`.

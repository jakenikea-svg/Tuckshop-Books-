# Repository settings

The public-facing metadata of this repository — the **About** panel, topics, social
preview and security switches — cannot be written by automation here: the GitHub
integration used for releases and pull requests gets `403 Resource not accessible by
integration` on every repo-level `PATCH`/`PUT`. So the canonical values live in this
file, version-controlled, ready to paste, and a maintainer applies them once in
**Settings**.

Applying this takes about two minutes. Everything below is copy-paste exact.

## 1. About panel

Repository home page → **About** (the gear icon, top right) → **Edit repository details**.

**Description** (213 characters, limit is 350 — paste verbatim, one line):

```
Offline-first bookkeeping for Zimbabwean tuckshops — USD and ZiG ledgers that never mix, customer credit, stock counts, cash reconciliation and profit reports. Kotlin, Jetpack Compose, Room, no network permission.
```

**Website:** leave **empty**. There is no hosted site, Play Store listing or demo —
an empty field is honest, a placeholder is not.

**Topics** (12, limit is 20; paste them one at a time, order is by relevance):

```
android
kotlin
jetpack-compose
room
offline-first
bookkeeping
small-business
zimbabwe
usd
zig
finance
mobile-money
```

**Include in the home page:**

| Box | Set it to | Why |
| --- | --- | --- |
| Releases | **on** | `v1.1.0` is the way to get the source of a known-good build |
| Packages | off | nothing is published to a registry |
| Deployments | off | nothing is deployed |
| Environments | off | same |

**Projects:** turn **off** (Settings → Features → uncheck Projects) — nothing is
tracked there.

**Wiki:** turn **off** (repo Settings → Features → uncheck Wikis). Documentation lives
in [`docs/`](README.md) next to the code it describes; a second, staler wiki would
start drifting immediately.

**Discussions:** optional. Issues are open; discussions are worth enabling only once
there are users asking open-ended questions.

## 2. Social preview

Repo **Settings → General → Social preview → Upload an image**.

Use [`docs/assets/social-preview.jpg`](assets/social-preview.jpg) — 1280×640 (2:1, the
size GitHub recommends), 210 KB (limit is 1 MB). It is a plain centre crop of the
illustration the app already ships
(`app/src/main/res/drawable/img_shop_welcome.jpg`), scaled to width 1280 with
ImageMagick. No text was added and no pixels were generated, so the preview shows what
the app actually contains.

Regenerate it if the artwork changes:

```bash
convert app/src/main/res/drawable/img_shop_welcome.jpg \
  -resize 1280x -gravity center -crop 1280x640+0+0 +repage \
  -quality 86 -strip docs/assets/social-preview.jpg
```

## 3. Security switches

**Settings → Code security:**

- **Private vulnerability reporting → Enable.** [`SECURITY.md`](../SECURITY.md)
  currently has to send reporters through a public "security contact request" issue
  because this is off; with it on, GitHub shows the private *Report a vulnerability*
  button and nothing sensitive is ever posted publicly.
- **Dependabot alerts** and **Dependabot security updates → Enable.** The build pins
  AndroidX/Kotlin/Room/Moshi versions in
  [`gradle/libs.versions.toml`](../gradle/libs.versions.toml) and updates are manual;
  alerts at least say when a pinned version has a known advisory.
- **CodeQL / code scanning:** optional. The app has no network surface, so the
  default query pack mostly reports Compose lint noise; running it is not a
  substitute for the unit tests.

## 4. Branch protection for `main`

**Settings → Branches → Add branch protection rule** for `main`:

- Require status checks to pass: **Unit tests (JVM + Robolectric)** — that is the job
  name in [`android-tests.yml`](../.github/workflows/android-tests.yml).
- Require a pull request before merging: **on**, with zero required approvals (this is
  a one-maintainer project; the point is that `main` only ever receives reviewed,
  CI-verified work, not that someone has to approve themselves).

The workflow's `paths:` filter means documentation-only pull requests get no run at
all — that is intentional, and it is why the numbers in `CHANGELOG.md` always name the
code commit a green run verified rather than "the branch".

## 5. Do it from the command line instead

With an account that has admin rights on the repository (the integration used for
release automation does **not**):

```bash
# description and topics
gh repo edit jakenikea-svg/Tuckshop-Books- \
  --description "Offline-first bookkeeping for Zimbabwean tuckshops — USD and ZiG ledgers that never mix, customer credit, stock counts, cash reconciliation and profit reports. Kotlin, Jetpack Compose, Room, no network permission." \
  --add-topic android,kotlin,jetpack-compose,room,offline-first,bookkeeping,small-business,zimbabwe,usd,zig,finance,mobile-money

# turn off the two features nobody uses
gh repo edit jakenikea-svg/Tuckshop-Books- --enable-wiki=false --enable-projects=false

# private vulnerability reporting
gh api -X PUT repos/jakenikea-svg/Tuckshop-Books-/private-vulnerability-reporting
```

Not scriptable: the social preview, and the three *Include in the home page* boxes
(Releases / Packages / Deployments). GitHub exposes no API for those — they are
Settings-page only.

## 6. What is already correct

Recorded here so nobody re-checks it: `default_branch` is `main`, the primary language
detects as Kotlin, Issues are enabled, the repository is public (`visibility: public`), the detected
language is Kotlin, and no licence is declared — matching the [licence section of the README](../README.md#licence).
Adding an actual licence file is a deliberate decision for the owner, not a missing
setting.

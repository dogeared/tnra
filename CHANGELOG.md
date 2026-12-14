# Changelog

All notable changes to TNRA are documented in this file.

## [11.0.2] - 2026-12-14

### Changed
- **Tab moves between post fields, not editor controls.** Pressing Tab in a rich text field now jumps to the next editable field (Shift+Tab goes back), skipping the editor's bold/italic/list buttons instead of stopping on each one. The toolbar buttons are out of the Tab order, so keyboard navigation through a post goes field to field.

## [11.0.1] - 2026-11-29

### Changed
- **CI actions run on Node 24.** GitHub is retiring the Node 20 action runtime and was warning on every job. `.github/workflows/tests.yml` now uses `actions/checkout@v7`, `actions/setup-java@v6`, `docker/setup-buildx-action@v4`, `docker/login-action@v4`, `docker/metadata-action@v6` and `docker/build-push-action@v7`. No inputs changed. The Docker actions only run in the publish job on `main`.

## [11.0.0] - 2026-11-29

### Added
- **Rich text editor on posts.** The eight long-text fields on a post (What I Don't Want You To Know, What and When, and Best/Worst for Personal, Family and Work) are now a WYSIWYG editor with bold, italic, strikethrough, heading, bulleted list, numbered list and quote. Completed posts show the same content formatted and read-only. On touch screens the toolbar buttons are 44px and the toolbar scrolls sideways when it runs out of room. Kryptonite stays a plain single-line field.
- **`db_plaintext.py` views the dev database decrypted.** A plain `SELECT` shows `ENC:...` for everything the app encrypts; this read-only script unwraps the data key with `TNRA_ENCRYPTION_MASTER_KEY` from `.env` and prints rows as the app sees them (`./db_plaintext.py post --id 4`, `--user <email>`, `--where`, `--json`). `./db_plaintext.py --audit` lists any value in an encrypted column that is stored unencrypted and exits non-zero if it finds one. It talks to the dockerized dev MySQL and needs the Python `cryptography` package.

### Changed
- **Post text is stored as markdown.** The editor reads and writes markdown, which is encrypted at rest exactly as before; there is no schema change and no migration. Posts written as plain text keep their line breaks (a single newline is a line break) and are only rewritten as markdown when someone edits and saves them. Markdown tables and images are not supported by the editor and are dropped when a post containing them is edited.
- **Email and Slack render the markdown.** Post emails convert each field to HTML and Slack notifications convert it to Slack's own formatting, so neither shows raw markdown syntax. Raw HTML typed into a post is now escaped in emails, and links with unsafe targets (`javascript:` and the like) are dropped. The CSV export contains the markdown source.

### Build
- New npm dependencies for the editor (`@tiptap/core`, `@tiptap/pm`, `@tiptap/starter-kit`, `@tiptap/markdown`, pinned at 3.34.0) and a new Maven dependency for server-side rendering (`org.commonmark:commonmark` and its strikethrough extension, 0.33.0). Vaadin's production frontend build rejects npm versions published in the last 24 hours, so pin `@NpmPackage` versions that are at least a day old.
- `__pycache__/` is ignored.

## [10.7.5] - 2026-11-05

### Changed
- **.github/workflows/tests.yml** - added sections to publish image to ghcr and to autodeploy to the nas

## [10.7.4] - 2026-11-03

### Added
- **`backup-to-gdrive.sh` is in the repo.** It dumps a group's MySQL database (`tnra_the_og` by default), gzips it and uploads it to the `tnra-backups` folder of a Google Drive Shared Drive with a service account, keeping the last 5 dumps locally in `backups/`. Settings come from `.env` next to the script: `GDRIVE_SHARED_DRIVE_ID`, `GDRIVE_FOLDER_NAME` and `MYSQL_ROOT_PASSWORD` (now listed in `.env.template`), plus optionally `DB_CONTAINER` (default `mysql-prod`) for a host where the group's database runs in another container. The key file `service-account.json` stays out of git (`*.json`), and so do the dumps (`/backups/` is now ignored). It runs nightly as a DSM Task Scheduler task on the NAS, where the-og now lives (dogeared-central-infra runbook, Part E).

## [10.7.3] - 2026-10-15

### Changed
- **`.env` hygiene.** `.env.template` lists only keys something still reads: the single-app-era `SPRING_*` / `VAADIN_PRODUCTIONMODE` / `TNRA_NOTIFY_SCHEDULE` block, `MAILGUN_KEY_PUBLIC`, the Datadog and logging keys are gone (the Keycloak keys stay, marked dev-only). The `mysql` service no longer has `env_file: .env` — it only needs the root password, which it gets explicitly, and the line was injecting every secret in the file into the MySQL container. Prune the production `.env` to match: `CLOUDFLARE_TUNNEL_TOKEN` (central infra), all `KEYCLOAK_*`, the `SPRING_*` block, `MAILGUN_KEY_PUBLIC`, `DD_*`, `LOGGING_LEVEL_*`; rename `BILLING_PORT` to `TNRA_BILLING_PORT`.

## [10.7.2] - 2026-10-15

### Changed
- **The Cloudflare tunnel and the shared Docker network move to dogeared-central-infra.** That repo (renamed from dogeared/keycloak; one compose project with `keycloak/` and `cloudflare/` components) now runs the connector and creates `tnra-shared`; this stack references the network as external and no longer defines `cloudflared` or the `cloudflare` profile. `tnra.start.sh` waits for the network instead of starting the tunnel; `tnra.service` orders itself after `central-infra.service`; `bootstrap.sh` no longer asks for the tunnel token; `CLOUDFLARE_TUNNEL_TOKEN` leaves `.env.template`. Routes are unchanged (container names). Cutover order is in that repo's README.

## [10.7.1] - 2026-10-15

### Changed
- **`cloudflared` runs in Docker.** The production tunnel connector is the compose service (`--profile cloudflare`, started by `tnra.start.sh` whenever `CLOUDFLARE_TUNNEL_TOKEN` is set) instead of a host-level systemd service. On `tnra-shared` it reaches this stack and the central Keycloak by container name, so tunnel routes are `http://tnra-landing:8080`, `http://keycloak:8080`, `http://tnra-billing:8082`, `http://tnra-<group>:8080` — host-port juggling is gone. Apps from other compose projects on the host are routed via `http://host.docker.internal:<port>` (`extra_hosts` on the service). Cutover (brief outage while routes are repointed): put the tunnel token in `.env`, `systemctl disable --now cloudflared`, `docker compose -f docker-compose.production.yml --profile cloudflare up -d cloudflared`, then change every public hostname's service in Zero Trust to the container form.

## [10.7.0] - 2026-10-15

### Changed
- **Keycloak moved out of this project.** `docker-compose.production.yml` no longer defines the `keycloak` service or the `keycloak-data` volume. Identity for every app on the host is now the central instance in the **dogeared/keycloak** repo — its own compose project that joins `tnra-shared` under the alias `keycloak`, so group containers keep using `http://keycloak:8080` and the `auth.<domain>` tunnel route keeps targeting `localhost:8180`; the move preserves the existing data volume (lift-and-shift, documented there). `bootstrap.sh` no longer prompts for Keycloak admin credentials or a Keycloak hostname; `.env.template`'s `KEYCLOAK_*` keys are dev-only (the disposable Keycloak in `docker-compose.yml` is unchanged). Runbooks point at the new repo. Deploy note: the old container keeps running until the cutover in that repo's README is performed — do that before or right after deploying this version, since `tnra.start.sh` will no longer start it on reboot.

## [10.6.7] - 2026-10-15

### Changed
- minor changes to docker-compose.production.yml in prep for moving to centralized keycloak

## [10.6.8] - 2026-10-15

### Fixed
- **Landing site had no favicon.** tnra.app now declares the same icon set as the group app — `/icons/icon-192.png` as the favicon, the 180×180 Apple touch icon, and the `#2D6A4F` theme colour — so a tab, bookmark or iOS home-screen shortcut for the landing site looks like TNRA instead of a blank globe. The icon files are copies of the group app's; `/icons/**` is now permitted anonymously (Vaadin 25 denies static paths by default, which is why the files alone would have 403'd).

## [10.6.6] - 2026-10-14

### Added
- **Slack setup guide in the Admin panel.** Admin → Integrations now has a collapsed "How to set up the Slack webhook" section above the URL field: the four steps of Slack's Incoming Webhooks flow (create app → activate incoming webhooks → add to a channel → copy the `https://hooks.slack.com/services/…` URL), what the URL looks like, that it's stored encrypted and only `hooks.slack.com` is ever called, what the activity line contains versus what the publishing toggles add (and how "Require" overrides a member's own Profile choice), how to stop, and a link to Slack's own documentation.

## [10.6.5] - 2026-10-14

### Added
- **"Cover everyone who isn't covered"** on the Profile → Billing tab. One button finds every other active member without a membership, names them in a confirmation, and then walks the gifter through one checkout per member: each completed Paddle checkout returns straight to the next member's gift checkout (`/billing?gift=<next>&queue=<rest>`), and the last one to the Billing tab. Closing a checkout stops the chain where it is; a member who gets covered mid-chain (someone else gifted them) is skipped automatically. One checkout per member is deliberate — every gift is its own Paddle subscription, so any single one can be stopped later without touching the others.

## [10.6.4] - 2026-10-14

### Added
- **"Free period ending" reminder emails** from the billing service. A member covered only by a time-boxed waiver — the group's trial or their own `comp_until` — has no card on file and would simply be denied at their next login when it lapses. A daily sweep (09:00 server time, `BILLING_REMINDER_CRON`) now emails them 7 days ahead (`BILLING_REMINDER_DAYS_BEFORE`) with a link to their group's Billing tab. Exempt groups/members and members who already pay (active or in dunning) are skipped, as is a member whose own waiver outlasts the group trial; one email per distinct end date (`billing_account.comp_reminder_for`, Flyway `V2`), so a later waiver gets its own and a daily run never repeats. Scope is members the billing service knows (a `billing_account` row). Sent through Mailgun with the landing site's settings — the billing container now receives `MAILGUN_KEY_PRIVATE` / `MAILGUN_URL` / `TNRA_NOTIFY_FROM` from `.env`, plus `BILLING_GROUP_URL_PATTERN` (default `https://{slug}.tnra.app`) for the link. Unconfigured Mailgun ⇒ the sweep logs and skips; a send failure is logged and retried next day.

## [10.6.3] - 2026-10-14

### Added
- **Provider-side double-charge guard at checkout.** Before creating a self-pay checkout the billing service now asks Paddle whether it already bills a live subscription (active / trialing / past_due) for that member in that group, and answers the same 409 the local guard uses. This catches the case the local guard cannot: our database lagging Paddle (webhooks down while a payment completed) so the account still reads "pending" while Paddle is already charging. Paddle has no email filter on subscriptions, so the lookup is customers-by-email → subscriptions-by-customer, matched on the checkout custom data (`group_slug` + `beneficiary_email`) — a member who pays for someone else's gift is the customer on that subscription but is not covered by it, and must not be blocked from buying their own. Gifts are unaffected (the entitlement check already covers them). Fails **open**: a Paddle error or outage logs a warning and the checkout proceeds, so an outage can never block a legitimate signup.

### Changed
- **Default founder notification address is `micah@tnra.app`** (was `tnra@dogeared.dev` since 10.6.1), forwarded through Cloudflare Email Routing. Production keeps using `TNRA_FOUNDER_EMAIL` from `.env`.

## [10.6.2] - 2026-10-14

### Changed
- **Provisioning templates cleaned up** (`tnra-cli provision`). The generated compose overlay no longer embeds the per-group billing token: it references `${TNRA_BILLING_API_TOKEN_<GROUP>}` from the deploy host's `.env`, and the CLI prints that line once — so the overlay can be copied and reviewed without leaking a credential (the IDE-only `.env` in the output dir still carries it). `INSTRUCTIONS.md` is rewritten for how deploys actually work today: run compose from the directory holding `.env`, Cloudflare-tunnel route (container name vs `localhost:<port>` for a host-level `cloudflared`), Nginx marked VPS-only, the billing-token step, the admin seed, and a troubleshooting list. The realm template enables Keycloak brute-force protection (10 failures → escalating lockout, max 15 min, no permanent lockout). The Cloudflare runbook's group steps now match (billing token in `.env`; "create the first admin user by hand" replaced by `seed-admin.sql`, since the realm import already creates the Keycloak user).

## [10.6.1] - 2026-10-14

### Changed
- **`BILLING_PORT` → `TNRA_BILLING_PORT`.** The billing container's host-port override now follows the same `TNRA_<service>_PORT` pattern as `TNRA_LANDING_PORT`. The old name is still read as a fallback (`${TNRA_BILLING_PORT:-${BILLING_PORT:-8082}}`), so an existing `.env` keeps working; rename it at your convenience.
- **`.gitignore` no longer fights test configs.** The ignore for `application.properties` is scoped to `**/src/main/resources/`, so `src/test/resources/application.properties` in every module is tracked normally instead of needing `git add -f`.
- **Legal pages' "Last updated" is October 14, 2026** (Privacy Policy, Terms of Service, Refund Policy) — they still showed June 21, 2026 although their wording changed with the move to Paddle.
- **Landing `tnra.notify.founder-email` has a default** (`tnra@dogeared.dev`), so a missing or mis-named env var degrades instead of failing the landing context at startup.
- **TODOS.md:** added the two next big features (externalize Keycloak to the centralized server; fully automated group provisioning, with self-serve onboarding as its end state); marked Slack Part 1/Part 2 and the temporary-password enforcement as shipped; rewrote the Lemon Squeezy "already subscribed" check for Paddle.

## [10.6.0] - 2026-10-14

### Added
- **Link previews for the landing site.** Every landing page now carries Open Graph and Twitter Card meta tags (`og:title`, `og:description`, `og:url`, `og:image` + size/alt, `twitter:card=summary_large_image`), so a `tnra.app` link pasted into Slack, LinkedIn, iMessage, X, etc. unfurls with a 1200×630 TNRA banner — the app's logo icon, wordmark and tagline in the design-system palette — instead of a bare URL. The tags are injected server-side by `LandingSeoListener` (scrapers don't run JavaScript), `og:url` reflects the page, and the absolute origin comes from `tnra.site.base-url` (default `https://tnra.app`; `TNRA_SITE_BASE_URL` to override on a dev host). The banner is served from `/images/og-banner.png`, which the landing security config now permits anonymously — Vaadin 25 denies all non-Vaadin paths by default, so static files were 403 before. The banner source (`tnra-landing-app/src/main/og-banner/og-banner.html`) documents how to regenerate it.

### Changed
- **Request-access notification sender is configurable** (`TNRA_NOTIFY_FROM`, default `tnra-landing@tnra.app`). The From was hardcoded; it must sit on the Mailgun sending domain in `MAILGUN_URL` for SPF/DKIM alignment or the notification lands in spam. Surfaced while debugging a silent notification failure: the configured Mailgun domain had been suspended for inactivity (403 "not allowed to send"), and the request was still saved. `.env.template` now documents the Mailgun URL format and the diagnostic, `TNRA_SITE_BASE_URL`, and the per-group `TNRA_BILLING_API_TOKEN_<GROUP>` convention; the landing compose service passes both new variables through.

## [10.5.1] - 2026-10-14

### Added
- **Security response headers on the billing service.** `billing.<domain>` is only called by machines but is publicly reachable, and scored a D on securityheaders.com. It now sends the same set as the two Vaadin apps — HSTS (2 years, `includeSubDomains`, forced on every response), Content-Security-Policy, Referrer-Policy and Permissions-Policy alongside the default `nosniff` / `X-Frame-Options: DENY` — on every response, permitted or denied. Being JSON-only it is stricter than the apps: the CSP allows no sources at all (`default-src 'none'`) and the referrer policy is `no-referrer`.

## [10.5.0] - 2026-10-14

### Added
- **Security response headers on the per-group app** (`tnra-app`), completing the set the landing site has had since 10.0.1: Content-Security-Policy, Referrer-Policy (`strict-origin-when-cross-origin`), Permissions-Policy, and HSTS forced on every response (2 years, `includeSubDomains`) alongside the existing `nosniff` / `X-Frame-Options: DENY`. A group subdomain (`<group>.tnra.app`) now scores an **A** on securityheaders.com instead of a C. The CSP allows nothing external — Paddle only ever runs on the landing site's `/pay` page — except `form-action`, which also lists the Keycloak origin (derived from the login registration's authorization URI): logout is a form POST whose success handler redirects to Keycloak's end-session endpoint, and Chrome applies `form-action` to that redirect. Vaadin's bootstrap still needs `'unsafe-inline'` / `'unsafe-eval'`, which is what keeps the grade at A rather than A+.

### Fixed
- **Landing CSP blocked Lumo's icon font.** `font-src 'self'` refused the `data:` URL Lumo embeds its `lumo-icons` font as (also used by the Upload component), so the browser logged a CSP violation and icon glyphs could render blank. Both apps now allow `font-src 'self' data:`; found while verifying the group app's policy in a real browser.

## [10.4.5] - 2026-10-14

### Fixed
- **Production build of both Vaadin apps failed** (`Could not resolve './generated/jar-resources/styles/theme.css?inline'`). 10.4.0 moved each app's CSS to `META-INF/frontend` (the Vaadin 25 jar-resources layout), which dev mode finds through the classloader but the Maven plugin's `build-frontend` goal only copies from `META-INF/resources/frontend`. Both production profiles now set `frontendResourcesDirectory` to `META-INF/frontend`. CI gained a `production-build` job (`-Pproduction package`) so the Vaadin bundle build is exercised on every PR — the test suite never enables that profile.

## [10.4.4] - 2026-10-14

### Fixed
- **Landing container could refuse to start on an existing database.** The landing schema is Flyway-managed since 10.2.1, but the production compose service had no baseline settings: a `tnra_landing` that already holds `request_access` (created before Flyway) has no schema-history table, which Flyway treats as an error. The landing service now sets `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` / `BASELINE_VERSION=0`, so an existing database is baselined and `V1` (which is `IF NOT EXISTS`) still runs harmlessly; an empty database migrates as before.
- **`tnra.start.sh` (systemd) now also brings up the billing service** (`--profile billing`) when `BILLING_ADMIN_TOKEN` is set in `.env`, the same way it adds the Cloudflare tunnel profile. Without it a reboot would restart the stack without billing.

## [10.4.3] - 2026-10-14

### Added
- **"Powered by Paddle" link** on every surface where a member can pay — the Profile → Billing tab, the membership (paywall / gift) page and the membership prompt. It opens a short dialog explaining that Paddle is the payment partner and Merchant of Record, that TNRA never sees card details, and that receipts, cancellation confirmations and failed-payment notices come **from Paddle**, not TNRA — so a member who cancels and gets an email from an unfamiliar sender knows it's genuine. Shown whenever Paddle is actually in the picture for the member — they're expected to pay, they still have a paid subscription on file (Update payment method / Keep / Cancel), or they still pay for someone else's — regardless of the group's exempt setting; hidden only when none of that applies.

## [10.4.2] - 2026-10-13

### Fixed
- **Billing tab for a covered (exempt) group.** Marking a group exempt (`group_billing.exempt`, the production "nobody pays" setting) entitles everyone, but it does not touch real Paddle subscriptions — and the Billing tab kept showing "cancelled through …", pay buttons for members without a subscription, and the gift section as if payment still mattered. The tab now leads with "Your membership is covered by your group — no payment is needed", hides buying and gifting, and, only for a member who is *still paying* (own subscription or gifts to others), says so with the next charge or end date and keeps Cancel membership / Stop covering so they can stop. A gifted member is told who is still paying for them. Entitlement responses now carry the `reason` (GROUP_EXEMPT, SUBSCRIPTION, …) in the group app's client.

## [10.4.1] - 2026-10-13

### Fixed
- **Lumo theme was not applied under Vaadin 25.** Vaadin 25 loads no theme unless the app shell declares one; the upgrade only added Lumo's *utility* stylesheet, so components rendered with their base styles — most visibly the stat reorder arrows and archive buttons on the admin Stats Config tab (black instead of the primary green / error red), and the same controls on the Profile "My Stats" tab. Both app shells now declare `@StyleSheet(Lumo.STYLESHEET)` ahead of the app's own CSS.
- **Header shifted 16px right versus production.** `MainLayout` had carried Lumo utility classes (`px-m`, `py-0`, and flex/gap classes on the drawer) that never took effect under Vaadin 24 because this app never loaded the utility stylesheet; 10.4.0 added `Lumo.UTILITY_STYLESHEET` and switched them on. The utility stylesheet is no longer loaded and the dead class references are removed, so header and drawer spacing come from `theme.css` exactly as before (measured: hamburger at 8px, wordmark at 60px, matching production).
- **Dev-mode only:** Vaadin 25 gates its dev tools on the client *address*, so through the nginx dev proxy the browser console showed "Dev tools functionality denied for this host". The config samples now allow the private ranges (`vaadin.devmode.hostsAllowed`). Don't pair it with `remoteAddressHeader` in this app: `forward-headers-strategy=native` makes Tomcat consume `X-Forwarded-For`, so a header check sees null and denies.

## [10.4.0] - 2026-10-13

Platform upgrade: **Spring Boot 3.5.11 → 4.1.1** (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3) and **Vaadin 24.9 → 25.3.2**. No functional changes intended; all 1005 tests pass and the dev site was re-verified end to end (OIDC login, uploads, Paddle checkout page + CSP, billing JSON, signed webhooks).

### Changed
- **Spring Boot 4.** Starters renamed/split per the 4.0 migration guide: `spring-boot-starter-web` → `-webmvc`, `-oauth2-client` → `-security-oauth2-client`, explicit `-flyway`, `-restclient` (the `RestClient.Builder` bean moved there), and test starters `-data-jpa-test` / `-restclient-test`. `@DataJpaTest` / `@AutoConfigureTestDatabase` moved to `org.springframework.boot.data.jpa.test.autoconfigure` / `org.springframework.boot.jdbc.test.autoconfigure`; `UserDetailsServiceAutoConfiguration` to `org.springframework.boot.security.autoconfigure`. The landing app now declares `spring-boot-starter-webmvc` explicitly (Boot 4 no longer registers the servlet security filter without it).
- **Jackson 3.** All `com.fasterxml.jackson.*` imports are now `tools.jackson.*` in the three Spring modules (the CLI is plain Java and untouched).
- **Vaadin 25.** Dev tooling (`vaadin-dev`: dev server, dev bundle, Copilot) is no longer part of `vaadin-core`; it is declared in each web module's default-on profile (`h2-local-development` in tnra-app, `development` in tnra-landing-app) so `-Pproduction` never includes it. The Lumo utility stylesheet is loaded explicitly (`@StyleSheet(Lumo.UTILITY_STYLESHEET)`). Stylesheets moved from the deprecated `META-INF/resources/frontend/` to `META-INF/frontend/`. `vaadin.pnpmEnable` → `vaadin.pnpm.enable`. A dedicated `VaadinTaskExecutor` bean (Vaadin refuses to pick between the email and Slack executors). Elemental JSON is gone: DOM event data is a Jackson `JsonNode` (`StatCard`). Node 24 is required for frontend builds.
- **Security semantics that changed underneath us and were restored:** `VaadinSecurityConfigurer` now defaults unmatched requests to `denyAll` (24: `authenticated`) — tnra-app sets `anyRequest(authenticated)` so `/uploads/**` profile images keep working for signed-in members. Vaadin 25 requires a parent layout to allow at least what its views allow, so `MainLayout` is `@AnonymousAllowed` (its signed-out welcome and error views are); each view keeps its own stricter rule.
- Tests adapted to Vaadin 25 internals: TabSheet panels attach lazily (test helpers walk `TabSheet#getComponent`), overlays require `UI.getCurrentOrThrow()`, `Page.setLocation` validates against the deployment configuration.
- Dependency bumps: jacoco 0.8.15, httpclient5 5.6.5, commonmark 0.30.1, picocli 4.7.7; `hibernate-validator` version now managed by Boot.

### Fixed (found during the upgrade)
- **Security headers were missing on every Vaadin page under Vaadin 25.** Spring Security writes response headers lazily, when the response commits; Vaadin 25's page handler commits in a way Spring's wrapper never observes, so `/pricing`, `/pay` and every group-app view shipped with no CSP / HSTS / nosniff (only Vaadin's own `X-Frame-Options`), while non-Vaadin paths still had them. Verified on the packaged production jar. Both web apps now make `HeaderWriterFilter` write eagerly, and the landing test pins it.

## [10.3.0] - 2026-10-13

Paddle billing, end to end, as exercised on the dev site: the paid flow, gifts, dunning and cancellation now all happen in the app.

### Security
- **Opening the Paddle checkout no longer grants access.** Paddle emits `transaction.created` / `transaction.updated` (status `draft`, nothing paid) the moment the overlay is opened. The webhook handler routed them by custom data to the member's PENDING account and mapped the unknown status to `ON_GRACE_PERIOD`, which is entitled — closing the overlay without paying unlocked the app. Only the nine entitlement events (`subscription.created/activated/updated/resumed/past_due/paused/canceled`, `transaction.completed/payment_failed`) are acted on now; everything else is recorded as ignored. Dunning keeps access only for a member who already has it; an unknown status never changes anything.
- **A gifted member no longer gets the gifter's Paddle portal.** The customer id on a gifted account is the gifter's (the gift was bought under their email), and the portal endpoint issued a session for it — the recipient could see and cancel every subscription the gifter pays for. Only a self-paid account's customer counts as the member's own now.

### Added
- **In-app cancellation.** *Cancel membership* (confirmation dialog) on the Profile → Billing tab schedules the cancellation at the end of the paid period; *Keep my membership* undoes it. *Stop covering* on each row of "Members you're covering" ends one specific gift the same way and shows "ends <date>" afterwards — no more guessing which of N identical "TNRA Membership" rows to cancel in Paddle. Only the recorded payer may end a gift. Billing API: `POST /api/v1/cancel`, `/resume`, `/covering/cancel`.
- **Card updates in the checkout overlay.** *Update payment method* uses Paddle's update-payment-method transaction (`GET /subscriptions/{id}/update-payment-method-transaction`), which opens in the same `/pay` overlay as a purchase and returns to the app; for a past-due subscription it also settles the outstanding charge. Billing API: `GET /api/v1/payment-method` (404 no subscription, 409 gifted).
- **Live subscription status on the Billing tab.** Reads the subscription from Paddle when the tab opens (never on the navigation gate): "cancelled and stays active through <date>", "free trial runs through <date>; first <plan> payment due <date>", "Next <plan> payment: <date>", "Paid through <date>", and the grace-period wording. Billing API: `GET /api/v1/subscription`.
- **Membership prompt and dunning banner.** A member who hasn't activated (or is suspended) sees the pay options under the home welcome and below every Profile tab. A member whose last payment failed sees a one-line warning bar above every page with *Update payment method* — they're still entitled and roam the whole app, so no single page would reach them.
- **Interstitial before the Paddle portal.** Invoices and receipts live only in Paddle's customer portal, which has no custom domain. *Invoices & receipts* now opens an in-app page that explains Paddle is the payment partner, counts down six seconds, and offers *Go to Paddle now* / *Stay here* (back to Profile → Billing).

### Changed
- **Pay page (`/pay`) has its own header and an explicit way back.** No landing-site nav; the TNRA link goes to the origin of the member's own group app (dynamic per group subdomain). The group app appends `done` (after a completed checkout) and `return` (closed without paying → the membership page, same mode) to the checkout URL; both are validated https-only. Closing the overlay unpaid never leads to the activating page.
- **Activating page** gives up after ~30s with an honest "no confirmation received yet" and both *Continue to TNRA* and *Back to membership* — never an indefinite spinner.
- **Navigation.** The header wordmark is a home link (it was a bare heading). The paywall page forwards an already-entitled member to Profile → Billing instead of showing pay buttons; it always offers *Back to profile*; a completed gift checkout returns to Profile → Billing (home bounced to Stats); `/profile?tab=billing` opens that tab directly.
- A gifted member sees no card / invoices / cancel controls — nothing in Paddle is theirs — and the status line names who is paying.

## [10.2.1] - 2026-10-13

### Fixed
- **Missing Flyway migrations for the billing and landing services.** Both run `ddl-auto=validate` with Flyway, but neither `V1__billing_schema.sql` nor `V1__request_access.sql` had ever been committed: the repo-wide `*.sql` ignore rule's exception (`!src/main/resources/db/migration/*.sql`) is anchored to the repo root and never matched the per-module paths, so `git add .` silently dropped them. Against a fresh MySQL both services failed at startup with `Schema-validation: missing table`. The migrations are now in the repo (landing's is `IF NOT EXISTS`, so a deploy whose table was created by hand is unaffected), the ignore exception is `!**/src/main/resources/db/migration/*.sql`, and each module has a classpath-presence regression test.
- **README local-dev steps corrected.** The main app does need an `application.yml` (its tracked `application.properties` carries no datasource, so it silently fell back to H2 and failed on MySQL-only migrations); `source .env` must not be used to load the encryption key (it also exports blank `SPRING_DATASOURCE_*`); the app must use the https proxy issuer for Keycloak and the JDK must trust the mkcert CA.

## [10.2.0] - 2026-10-12

### Added
- **Paddle checkout page on the landing site (`/pay`).** Paddle's hosted checkout needs a page on the seller's own domain that includes Paddle.js: the `checkout.url` returned for a transaction is the dashboard's *default payment link* with `?_ptxn=…` appended, and Paddle.js on that page opens the overlay. Without such a page the membership screen's "Pay" buttons went nowhere. The new `PayView` (`https://tnra.app/pay`, anonymous) loads Paddle.js, initializes it with a **client-side token** (`PADDLE_CLIENT_TOKEN` → `tnra.paddle.client-token`) in the configured environment (`PADDLE_ENVIRONMENT`, `sandbox`|`production`), and on `checkout.completed` forwards the member to the group app's `/billing/activating` via the transaction's `custom_data.redirect_url` (https-only). Blank token ⇒ the page explains checkout isn't configured; self-host deploys need nothing.
- **Path-scoped security headers.** `/pay` gets a CSP that admits `cdn.paddle.com` (script), `buy.paddle.com` / `sandbox-buy.paddle.com` (frame) and `*.paddle.com` (connect/img), plus a Permissions-Policy that allows the Payment Request API for the Paddle frames. Every other path keeps the existing A-grade policy unchanged.
- Production compose passes `PADDLE_CLIENT_TOKEN` / `PADDLE_ENVIRONMENT` to the landing container; `PRODUCTION.*.md` and `BILLING_PLAN_LOCAL_TESTING.md` describe the default-payment-link setup.

## [10.1.1] - 2026-10-12

### Changed
- **Billing provider is now Paddle (Merchant of Record), replacing Lemon Squeezy.** `tnra-billing-app` creates hosted checkouts via the Paddle Billing API (`POST /transactions`), opens the Paddle customer portal, and consumes Paddle webhooks verified by the `Paddle-Signature` HMAC. Configuration moves from `LS_*` to `PADDLE_API_KEY`, `PADDLE_API_BASE` (defaults to **sandbox**; set `https://api.paddle.com` for live), `PADDLE_WEBHOOK_SECRET`, `PADDLE_PRICE_MONTHLY`, and `PADDLE_PRICE_YEARLY`. Entitlement rules, the per-group token API, the admin/provisioning API, and the CLI flags are unchanged. `PRODUCTION.*.md` and `BILLING_PLAN_LOCAL_TESTING.md` describe the Paddle setup.
- **CI tag step checks the remote for an existing tag.** The checkout is shallow and has no tags, so the old local check tried to re-push an existing tag and failed the run.
- **Public legal pages name Paddle as the Merchant of Record.** The Privacy Policy, Terms of Service, and Refund Policy on the landing site (and the combined "The Fine Print" page) now reference Paddle for hosted checkout, receipts, taxes, and refunds, matching the billing service.

## [10.1.0] - 2026-06-30

### Added
- **Legal pages on the public landing site.** New **Privacy Policy** (`/privacy-policy`), **Terms of Service** (`/terms-of-service`), and **Refund Policy** (`/refund-policy`) pages, each rendered from a Markdown content file. A new top-level nav item **"The Fine Print"** (right of "Request Access") opens `/fine-print`, which embeds all three policies as stacked, anchor-linkable sections. Individual links to the three standalone policy pages appear in the footer of every landing page. Contact email is support@dogeared.dev. (Forward-ported from 9.2.0 on the maintenance line; completes 9.2.x → 10.x parity.)

## [10.0.4] - 2026-06-30

### Security
- **Landing site security headers → A on securityheaders.com.** Forward-ports the 9.2.1 hardening to the 10.x line: `tnra-landing`'s `SecurityConfig` now sends **HSTS**, **Content-Security-Policy**, **Referrer-Policy**, and **Permissions-Policy** (X-Content-Type-Options and X-Frame-Options were already present from Spring Security defaults). HSTS is forced on every response because the Cloudflare tunnel hides the HTTPS scheme from the origin, so Spring's secure-only default never fired. The CSP is `'self'`-based (system fonts, no CDNs) but keeps `'unsafe-inline'`/`'unsafe-eval'` for Vaadin's bootstrap (an A, not A+).

### Docs
- `PRODUCTION.cloudflare.md`: enable **SSL/TLS → Edge Certificates → Always Use HTTPS** to 301-redirect `http://` → `https://` at the Cloudflare edge — the redirect is a Cloudflare setting, not app code. Added a TODO to apply the same headers to `tnra-app` / per-group subdomains.

## [10.0.3] - 2026-06-30

### Added
- **Crawlable navigation + apex pricing for non-JS clients (`LandingSeoListener`).** Forward-ports the 9.2.3 + 9.2.4 landing fixes to the 10.x line (supersedes `PricingSeoListener`). The landing nav and prices are Vaadin-rendered, so the server HTML had no links and the apex (`tnra.app` — the domain a Merchant-of-Record registers and checks) had no price. Now every page's server HTML carries a `<noscript>` nav to all public pages, and the **home page** shows a compact "Simple, per-member pricing" band ($7/mo, $60/yr per member, 60-day free trial, taxes-at-checkout) plus injected `Product`/`Offer` JSON-LD + `<noscript>` summary on `/` and `/pricing`, so a non-JS checker sees the price on the apex it actually fetches.

## [10.0.2] - 2026-06-30

### Changed
- **Pricing page now states the trial and tax terms.** Each hosted plan spells out the **60-day free trial** and the **full recurring price that applies after it** ($7/month or $60/year per member), and the page notes that **prices exclude tax — applicable taxes are calculated at checkout**. This aligns the public pricing with what a Merchant-of-Record checkout shows the buyer, which the MoR domain review requires. (Forward-ported from 9.2.2 on the maintenance line.)

### Added
- **Crawler-visible pricing (`PricingSeoListener`).** The pricing page is a Vaadin view, so its prices only render after the client-side bootstrap — a non-JS automated checker fetching the raw HTML saw an empty shell with no prices. A Vaadin `IndexHtmlRequestListener` now injects schema.org `Product`/`Offer` **JSON-LD** and a `<noscript>` summary into the `/pricing` server HTML, so the prices, trial, and tax note are present without executing JavaScript.

## [10.0.0] - 2026-06-21

### Added
- **Per-member billing (Lemon Squeezy Merchant of Record).** A new central `tnra-billing-app` service is the single source of truth for entitlement across all groups. It owns its own `tnra_billing` schema and exposes a per-group-token-authenticated API: entitlement checks, hosted-checkout creation, customer-portal links, and "covering" (gift) lookups, plus a Lemon Squeezy webhook sink (HMAC-verified) and a provisioning/admin API guarded by `X-Admin-Token`. Billing is **off by default** — open-source self-host runs the full app with no payment surface; SaaS deploys opt in.
- **Entitlement gate + membership page in `tnra-app`.** When billing is enabled, a global navigation gate forwards non-entitled members to a `/billing` membership page where they self-pay (monthly $7 / yearly $60) via hosted Lemon Squeezy checkout, or manage their card via the hosted Customer Portal. No card data ever touches the app. Entitlement **fails open** (a central outage never locks members out) and is briefly cached.
- **Gift a membership.** A member can pay for another member: the Profile **Billing** tab (and `/billing?gift=<email>`) lets an active member pick another member and check out on their behalf. The payer is always the authenticated user; the beneficiary is validated as a real group member.
- **Profile → Billing tab** consolidating everything in one place: membership status (pay options shown only when there's no active subscription; "Update payment method" always shown), a "Gift a membership" section, and a "Members you're covering" list. Billing-service calls are lazy (only when the tab is opened). The status blurb reflects actual state — active, gifted-by-someone, or a call to activate.
- **Post-checkout "activating" page** that polls entitlement (cache-bypassing) and forwards the member into the app the moment the webhook confirms payment, eliminating the perceived lag without granting access before payment.
- **Provisioning support for billing.** The `tnra-cli` `provision` command registers a new group with the central service (`--billing-api-url` / `--billing-admin-token`, plus `--billing-exempt` / `--trial-days`), minting and embedding the group's per-group token.
- **Docs:** `BILLING_PLAN_LOCAL_TESTING.md` (end-to-end local setup), "Central Billing Service" sections in `PRODUCTION.vps.md` and `PRODUCTION.cloudflare.md`, billing env in `.env.template`, and a `tnra-billing-app` Dockerfile.

### Changed
- **Checkout guards.** A self-payer can't start a second subscription over an active one, and a gift is rejected (409) when the beneficiary is already settled (active sub, trial, exempt, or an existing gift) — except a member in dunning (`ON_GRACE_PERIOD`), who is still giftable as a rescue that supersedes the failing subscription.
- **Customer portal link** now falls back to any subscription a member pays for, so a pure gifter (no subscription of their own) can still reach the portal that lists everything they pay for.
- **Entitlement responses carry the payer's email** so the group app can show "gifted by …".
- Billing service `SecurityConfig` permits the `/error` dispatch so a controller's real status (e.g. the webhook's 401 on a bad signature) reaches the caller instead of being masked as 403.

### Fixed
- **`tnra-billing-app` schema validation on MySQL.** `billing_webhook_event.raw_payload` is mapped to `LONGTEXT` (`@JdbcTypeCode(LONGVARCHAR)`) to match the Flyway migration; plain `@Lob` failed Hibernate `validate` against the real column type.
- **`/actuator/health` returned 403.** Added `spring-boot-starter-actuator` to `tnra-billing-app` so the health endpoint (referenced by the local guide and both production canary steps) actually exists.

## [9.1.3] - 2026-06-13

### Changed
- **Pricing page updated.** Hosted plans are now **Hosted per Month** ($7 / month / member) and **Hosted per Year** ($60 / year / member, featured), replacing the previous per-member / Hosted Group tiers; both list the same feature set with 24-hour chat support. Minor copy capitalization fixes.

## [9.1.2] - 2026-06-07

### Added
- **Cross-page section links.** A content block can declare an anchor with `#id` in its directive (e.g. `:::cards squares #the-tnra-way`); linking with `/?to=<id>` from any landing page scrolls that section into view server-side. The About Us page now links to The TNRA Way section on the home page. Documented in `content/README.md`.

### Fixed
- **Navigating to a landing page now lands at the top.** About Us / Pricing preserved the previous scroll position on SPA navigation (e.g. you'd arrive mid-page). Scroll handling is centralized in `LandingChrome` and applied by all landing views: scroll to the `?to=` section if present, otherwise to the top.
- **Paragraph spacing.** Prose paragraphs (`.content-prose`) and section intros (`.cards-intro`) had too little/no gap between paragraphs; both now have clear vertical spacing.

### Changed
- Section `#anchor` jumps land below the sticky nav via `scroll-padding-top` on `html` (Vaadin's `@CssImport` pipeline strips `scroll-margin-top`, so the offset lives on the scroll container instead).

## [9.1.1] - 2026-06-07

### Fixed
- **Clean production build no longer fails the first time.** Added Vaadin's `prepare-frontend` goal ahead of `build-frontend` in `tnra-app` and `tnra-landing-app` — it generates the `flow-build-info.json` token file `build-frontend` reads, which a freshly cleaned `target/` was missing (the old "run it twice" workaround).
- **Missing `TNRA_FOUNDER_EMAIL` in `.env.template`** — referenced by `docker-compose.production.yml` but absent, causing a "variable is not set" warning.

### Changed
- **Pom versions now match the `VERSION` file** (had drifted to 9.0.0 since the reorg). Added a `version-check` CI job that fails if any module pom version differs from `VERSION`.
- **Landing host port is configurable** via `TNRA_LANDING_PORT` (default 8081) in `docker-compose.production.yml`, for when 8081 is already in use on the host.

## [9.1.0] - 2026-06-06

### Added
- **About Us (`/about-us`) and Pricing (`/pricing`) pages** on the public landing site, reachable from a shared nav (`About Us | Pricing | Request Access`).
- **The TNRA Way** section on the home page — an intro plus a "Cadence" grid of Daily/Weekly/Monthly/Yearly squares — and a Request Access CTA below it.
- **Landing content externalized to Markdown.** All copy now lives in `tnra-landing-app/src/main/resources/content/*.md` using a documented "modified Markdown" (plain Markdown plus `:::` container directives: `:::cards squares|features|pricing`, `:::hero`, `:::cta`, `:::form`). New `LandingContentParser` + `LandingContentRenderer`; the `:::form` block stays a live component with all labels/messages externalized. Format reference in `content/README.md`. Editing copy now needs only a redeploy.
- **Optional HTTP Basic gate for the landing site** to password-protect a production deploy for private review before launch. Off by default (public); enable with `TNRA_BASIC_AUTH_ENABLED` / `TNRA_BASIC_AUTH_USERNAME` / `TNRA_BASIC_AUTH_PASSWORD` (wired into `docker-compose.production.yml`, `.env.template`, `application.yml.sample`). Fails fast if enabled without credentials.

### Changed
- **"Real-time Slack notifications" → "Optional Slack integration"** on the home page.
- **Request Access links scroll to the form server-side** (`?to=request-access` handled in `LandingView.afterNavigation` via `Component.scrollIntoView`) so the jump works from any page with no inline JavaScript; clicking the **TNRA logo** always scrolls to the top of the home page.
- **Cadence squares** are centered and wrap evenly (4 → 2×2) with top-aligned, left-aligned body text; section spacing tightened.

### Docs
- Documented how to build and deploy only the landing container independently of the main app (`PRODUCTION.cloudflare.md`, `PRODUCTION.vps.md`).

## [9.0.0] - 2026-06-04

### Changed (breaking — structural)
- **Project restructured into a Maven multi-module layout.** The repo root is now a parent aggregator (`<packaging>pom</packaging>`, modules: `tnra-app`, `tnra-cli-app`, `tnra-landing-app`). The main app's `src/`, `pom.xml`, `Dockerfile`, and `docker-entrypoint.sh` moved into `tnra-app/`; `cli/` was renamed to `tnra-cli-app/`; `landing/` was renamed to `tnra-landing-app/`. **No Java code or package names changed** — every import stays identical, and 702 tests (661 main + 33 CLI + 8 landing) pass unchanged from root via `./mvnw clean test`.
- **Per-group docker-compose template** (`tnra-cli-app/src/main/resources/templates/docker-compose.yml.tmpl`) now points its build context at `./tnra-app` instead of `.`, so the production Dockerfile inside `tnra-app/` resolves correctly when the compose runs from `~/tnra/` on the VPS.
- **Main app artifactId renamed `tnra` → `tnra-app`** to match the new module directory name (was previously `tnra` because the main app lived at the repo root). The Maven Reactor Summary now reads `tnra-app` / `tnra-cli` / `tnra-landing` under the `TNRA` parent, which is unambiguous. Produced JAR is now `tnra-app/target/tnra-app-9.0.0.jar` (was `tnra-9.0.0.jar`). All Dockerfile / Procfile references use `*.jar` globs, so no runtime references break.
- **Module versions aligned at 9.0.0.** Previously `tnra` was `0.0.1-SNAPSHOT`, `tnra-cli` was `1.0.0`, and `tnra-landing` was `1.0.0-SNAPSHOT`. All three now report 9.0.0, matching `VERSION` and the git tag.
- **Operator commands.** From the repo root, `./mvnw clean test` runs every module's tests. To scope a build to just the main app (skipping the landing Vaadin frontend build), use `./mvnw -pl tnra-app -am clean package -Pproduction -DskipTests`. `spring-boot:run` requires `-pl tnra-app` since the aggregator isn't itself a Spring Boot app. Updated in PRODUCTION.vps.md, PRODUCTION.cloudflare.md, and the per-group instructions template.
- **Documentation updated** for the new paths: README's *Project Structure* tree, both PRODUCTION docs, `CLAUDE.md` test directory, and the CLI's `instructions.md.tmpl`. `Procfile` and `bootstrap.sh` printed-instructions updated to reference `tnra-app/target/*.jar` and `tnra-cli-app/target/tnra-cli.jar`.
- **CI**: `.github/workflows/tests.yml` `cd cli` → `cd tnra-cli-app`; JaCoCo coverage path → `tnra-app/target/site/jacoco/jacoco.csv`. `./mvnw verify` from root unchanged (aggregator runs all modules).

### Changed (dev & deploy workflow)
- **Dev runs the apps from the IDE; only infrastructure runs in Docker.** `docker-compose.yml` no longer defines any app container — it brings up MySQL, Keycloak, and the Nginx proxy on the `tnra-shared` network. The main app (`tnra-app`, port 8080) and landing app (`tnra-landing-app`, port 8081 via `SERVER_PORT`) run from the IDE or `./mvnw -pl <module> spring-boot:run`; Nginx reaches them via `host.docker.internal` (`nginx/sites/tnra-landing-dev.conf` repointed from the `tnra-landing` container to `host.docker.internal:8081`). The production landing config moved to `nginx/sites-disabled/tnra-landing.conf` so the dev proxy — which `include`s every `nginx/sites/*.conf` — no longer fails to start on the now-absent `tnra-landing` container. The CLI always runs from the command line.
- **Shared Docker network unified to `tnra-shared`.** `docker-compose.production.yml` and the per-group template previously used `tnra-production-shared`, a transition name introduced to coexist with the (now retired) single-tenant deployment. With that gone, all infrastructure and group containers — dev and prod — share one `tnra-shared` network, so a single generated group `docker-compose.yml` works identically in both environments.
- **Local multi-group testing is a Docker flow.** Group containers join the dockerized dev infra: `docker compose -f docker-compose.yml -f provision/<group>/docker-compose.yml up --build -d <service>`, reachable at `https://<group>.dev.dogeared.dev` through the proxy. The group reads `TNRA_ENCRYPTION_MASTER_KEY` from the repo-root `.env`.
- **New "Bringing the Stack Up" sections** in both PRODUCTION guides give one-liners for the shared/global infrastructure and a loop to bring up every site under `provision/`.

### Fixed
- **Landing app runs zero-config from the IDE.** Its `application.yml` dev defaults connected as `root` with `${MYSQL_ROOT_PASSWORD:changeme}`, so an IDE run (no env vars set) was denied by the dev MySQL container. The dev defaults now use the auto-created `tnra` user (same as the main app) against a pre-created `tnra_landing` database — `mysql/init-local-user.sql` creates the database and grants `tnra`. Because `application.yml` is gitignored (local dev only), those defaults ship as a tracked `tnra-landing-app/src/main/resources/application.yml.sample` — copy it to `application.yml` for IDE dev (README notes this). Production does not use `application.yml` at all: the landing container runs on env from `docker-compose.production.yml` (datasource as `root`, etc.) plus Spring defaults.
- **Landing founder-email env var in production.** `docker-compose.production.yml` set `TNRA_FOUNDER_EMAIL`, which only bound to `tnra.notify.founder-email` via the app's `application.yml` placeholder; switched to `TNRA_NOTIFY_FOUNDER_EMAIL` (direct Spring relaxed binding), matching the dev compose and the 8.6.0 fix. The host `.env` key stays `TNRA_FOUNDER_EMAIL`; `bootstrap.sh` now seeds it.
- **Single-tenant leftovers removed from docs and scripts.** The old single `server`/`tnra` container is gone, so `docker compose logs -f server`, bare `docker compose up --build -d`, and the `tnra.start.sh` / `tnra.stop.sh` systemd scripts (which did `docker stop tnra`/`mysql`/`proxy`) were rewritten to the shared-infra + per-group model across both PRODUCTION guides and `MIGRATION-V3-STATS.md`.
- **Stale multi-module command references.** `bootstrap.sh` (`cd cli` → `tnra-cli-app`), README dev commands (`./mvnw spring-boot:run` → `./mvnw -pl tnra-app spring-boot:run`), and several bare `./mvnw clean package` invocations now scope to the right module.

### Migration notes
- **Local dev**: pull, then run `./mvnw -pl tnra-app -am clean package` once to populate the new module's `target/`. IDE projects may need to re-import the root pom.
- **VPS deployment**: `git pull` on the VPS. The next deploy needs the JAR at `tnra-app/target/*.jar` instead of `target/*.jar`; updated build commands in PRODUCTION.vps.md reflect this. Existing per-group `docker-compose.yml` files in `~/tnra/provision/<group>/` will need regeneration via the CLI to pick up the new `./tnra-app` build context — or hand-edit the `context:` line.
- **Heroku**: `Procfile` updated to reference `tnra-app/target/*.jar`. No app-side changes needed beyond a redeploy.
- **No database migration**, no Java source changes, no Vaadin frontend changes.

## [8.6.0] - 2026-06-03

### Added
- **Home-screen install icon.** Adding the app to a mobile home screen now shows a branded forest-green **TNRA** icon and the short label `TNRA` (previously iOS rendered a generated letter glyph with the truncated page title "TNRA-Takingthe..."). Wired by hand through `AppShellConfigurator` — a static `manifest.webmanifest` (icons + `short_name`, `display: standalone`, brand colors) for Android, plus an `apple-touch-icon` link and `apple-mobile-web-app-*` meta tags for iOS. Works across iOS Safari, iOS Chrome/Edge/Firefox (all WebKit), and Android browsers. Implemented manually rather than via `@PWA` because Vaadin 24.9.9's `@PWA` `build-frontend` step crashes the production build (`MissingNode cannot be cast to ObjectNode` reading the token file). Icons are full-bleed opaque squares (iOS renders transparency as black and rounds corners itself), generated on-brand per DESIGN.md.

### Fixed
- **Stay logged in for the full 30 days.** The `JSESSIONID` cookie had no `Max-Age`, so it was a browser-session cookie the browser discarded on close — users were logged out (then silently re-authenticated via Keycloak's still-valid SSO session) well before the 30-day server session expired. Added `server.servlet.session.cookie.max-age=30d` to `application.properties` (baked default, so every deployment inherits it on the next redeploy) and mirrored it as `SERVER_SERVLET_SESSION_COOKIE_MAX_AGE` in the provisioning `docker-compose` template. Server-side sessions remain in-memory, so a redeploy still triggers a (silent) re-auth; a persistent session store is tracked as a follow-up.
- **Local dev: `tnra-landing` failed to start.** `docker-compose.yml` set `TNRA_FOUNDER_EMAIL`, which doesn't bind to the `tnra.notify.founder-email` property (Spring relaxed binding expects `TNRA_NOTIFY_FOUNDER_EMAIL`); the landing context failed on startup. Renamed the env var so it resolves.

## [8.5.0] - 2026-05-18

### Added
- **Download my data (member-side).** Members can now download a CSV of their own posts from Profile → *Download my data*. Optional date range (`From` / `To` pickers filter by `post.start`) or an *All my data* checkbox that bypasses the range. The CSV includes timestamps, all body fields (intro, personal/family/work best/worst), and one column per stat the member has ever recorded a value for. Stat columns are headered with `emoji + label` (e.g. `💪 Exercise`) and ordered by `display_order`. UTF-8 with BOM so Excel renders emoji correctly.
- **Member data export (admin tab).** Admin → *Data Export* lets admins download the same CSV for any group member. Member is picked from a ComboBox; same date-range / all-data controls. Downloaded filename includes the member's first name.
- **Encryption-trade-off warning.** Both the member and admin sections show a red-tinted warning paragraph explaining that the downloaded CSV is in plaintext and leaves the encrypted-at-rest database.

### Changed
- **Profile view re-organized into a tabbed layout** (matches the AdminView pattern). Four tabs: *Basic Info* (image, name, phone), *Notifications* (email notification toggle + Slack publishing), *My Stats* (personal stat definitions), *Export* (the new download-my-data section). Each settings tab has its own *Save Changes* button — both invoke `saveProfile()` which still persists every field at once, so editing across tabs without saving doesn't lose work.
- **Personal stats marked with `(p)` in the exported CSV.** Header for a personal stat column is now `emoji label (p)` (e.g. `💪 Push-ups (p)`); global stats are unchanged.
- **Active stats included even when the user has no data yet.** The CSV now has a column for every active global stat and every active personal stat for the user, in addition to any stats they have historical values for. Cells are blank when no value exists.
- **Export filename reflects the selection.** `tnra-posts-all.csv`, `tnra-posts-from-{date}-to-{date}.csv`, `tnra-posts-from-{date}.csv`, or `tnra-posts-through-{date}.csv` for the member-side download. The admin variant prepends the member name.
- **"Required by group settings" badge now wrapped in parens** so the override marker reads as a clarifying note rather than a competing label.
- **Slack publishing checkboxes use `setEnabled(false)` for the disabled-by-group state** (was `setReadOnly(true)`). Vaadin renders the disabled theme on first paint with `setEnabled`; the previous read-only setting only showed the primary color until a follow-up property push styled it correctly on the next round-trip.

### Fixed
- **Download CSV is fully gated when nothing is selected.** Disabling the button alone wasn't enough — the button is wrapped in an `Anchor`, and clicking a disabled button inside an `<a>` still triggers the link's navigation. Now the `Anchor`'s `href` (the `StreamResource`) is also detached when the selection is empty and re-attached only when the user picks at least one date bound or checks *All my data*. Admin tab additionally requires a member to be selected. Open-ended ranges (from-only / to-only) are fully supported by the service — from-only exports forward to the most recent post (including in-progress); to-only exports from the beginning of time up to that date.

### Internal
- New `PostDataExportService` + `PostDataExportServiceImpl` (uses Apache Commons CSV 1.13.0 for RFC-4180 compliant quoting of multi-line text and special characters). Posts come back from JPA already decrypted via the existing `EncryptedStringConverter` / `EncryptedIntegerConverter` — no extra crypto work needed in the export path.

## [8.4.0] - 2026-05-16

### Added
- **Landing page service (`tnra-landing`).** New standalone Spring Boot + Vaadin service hosted at `tnra.app`. Includes a public landing page describing TNRA and a request access form (group name, contact name, email, estimated size, description). Submissions are persisted to a dedicated `tnra_landing` MySQL database and trigger a Mailgun email notification to the founder. Per-IP rate limiting (5 requests/hour) is enforced. The service is fully public — no Keycloak dependency.
- **Production infra for the landing service.** `docker-compose.production.yml` adds a `tnra-landing` container on port 8081 connected to the shared MySQL. `nginx/sites/tnra-landing.conf` routes `tnra.app` and `www.tnra.app` to the container with HTTPS and HTTP→HTTPS redirect.

### Fixed (landing build flow)
- **Local Docker build was running the full Vaadin frontend build inside the Maven builder container.** Under Docker Desktop on macOS the embedded npm would crash with `Exit handler never called!` after tens of minutes, leaving the resulting JAR with no `META-INF/VAADIN/webapp/VAADIN/build/` bundle. `landing/Dockerfile.dev` is now runtime-only (matches `Dockerfile` for the main app): the JAR is built on the host with `mvn package -DskipTests -Pproduction` first, then Docker just packages it.
- **`<vaadin.version>` bumped from 24.9.9 → 24.9.10** in `landing/pom.xml`. 24.9.9's `vaadin-maven-plugin` shipped Jackson 2.19.1 while Spring Boot 3.5.11 pulls 2.19.4, triggering a `MissingNode → ObjectNode` ClassCast inside Vaadin's reflector class loader during `build-frontend`. 24.9.10 aligns the versions.
- **`SecurityConfig.filterChain` no longer calls `authorizeHttpRequests(...).anyRequest().permitAll()`.** The transitive `vaadin-spring` (24.9.11) adds its own `requestMatchers(...)` inside `VaadinSecurityConfigurer.init()`, which trips a Spring Security 6.5 assertion (`Can't configure requestMatchers after anyRequest`) when `anyRequest()` is called before init runs. `@AnonymousAllowed` on `LandingView` is what actually grants public access — Vaadin's configurer reads the annotation.
- **`docker-compose.yml` sets `VAADIN_PRODUCTIONMODE=true`** for the `tnra-landing` service. Redundant once the production JAR is host-built (the bundle in the JAR is the authoritative signal), but explicit about runtime intent.

## [8.3.1] - 2026-05-16

### Changed
- **Coverage badge moved off `main`.** The JaCoCo coverage badge SVG is now stored on a dedicated orphan `badges` branch rather than being committed back into `main` by CI. `main`'s history reflects human intent only; the bot push lands on a separate branch and never triggers the main workflow. The README badge now references the SVG via the raw GitHub URL pointing at the `badges` branch.

## [8.3.0] - 2026-05-14

### Added
- **Slack post publishing — three-layer opt-in.** Group admins can now choose to publish post content (body, stats, or both) to Slack when a member finishes a post. Admin → Integrations → Slack now has three new checkboxes: *Publish post data to Slack* (master toggle), *Require publishing stats*, and *Require publishing post body*. When the master is off, the existing one-line activity notification is the only Slack message (today's behavior — defaults are all `false`).
- **Encryption-trade-off warning in Admin.** The Slack publishing section in Admin → Integrations now shows a prominent warning that enabling publishing means content leaves the encrypted-at-rest database and becomes visible in the Slack workspace.
- **Per-member Slack publishing preferences.** When the group master toggle is on, members see a *Slack publishing* section in their profile with two checkboxes (publish my stats, publish my post body). If the group also requires one of those at the global level, the matching member checkbox is force-checked and read-only — and a visible *"Required by group settings"* badge is shown next to it so the override is obvious without hovering. The member's stored value is preserved so flipping the override off later restores their original preference.
- **Body-before-stats ordering with consistent multi-line indentation.** When both body and stats are sent, the post body appears first, followed by the stats block. Each body field renders with its label on its own line and its value as a Slack blockquote underneath; every newline-separated line of the value gets its own `>` prefix so long, multi-paragraph entries (especially *Worst*) stay flush under their section header instead of breaking out of the quote block after the first line.
- **Encryption-aware design.** Post fields and stat values remain encrypted at rest (existing `EncryptedStringConverter` / `EncryptedIntegerConverter`). They're decrypted at JPA load time before the Slack renderer reads them, so plaintext only leaves the server when the group and member have both opted in.

### Changed
- **Consistent Save button styling.** The profile Save button and the Admin Integrations Save button now both read *"Save Changes"* with the primary theme variant and a check icon, so the two settings screens feel uniform.

### Database
- Flyway `V12__slack_publish_controls.sql` adds three columns to `group_settings` and two to `users`, all defaulting to `FALSE` so existing groups/users keep today's behavior.

## [8.2.0] - 2026-05-12

### Added
- **Stats view becomes the default landing page when an in-progress post exists.** After authentication, members with an active in-progress post are forwarded straight to `/stats` from the home route (`/` or `/main`) so they can update weekly stats with one fewer click. The welcome view still renders when there's no in-progress post (so navigating to `/` does not silently start one). Implemented via a Vaadin `BeforeEnterObserver` on `MainView`.
- **30-day authentication window.** `server.servlet.session.timeout` raised from 24h to 30d and Keycloak realms now declare `ssoSessionIdleTimeout` and `ssoSessionMaxLifespan` of 2,592,000 seconds (30 days). Applied to the dev realm (`keycloak/tnra-realm.json`) and the CLI template for new groups (`cli/src/main/resources/templates/realm.json.tmpl`). Existing per-group production realms must be updated manually via the Keycloak admin UI; see PRODUCTION.vps.md → Hardening Keycloak → Extending SSO session lifetime.

## [8.1.16] - 2026-05-11

### Fixed
- **Accidental field wipes now require confirmation.** Post fields auto-save on blur via the Vaadin Binder. Previously, a stray `Cmd+A` + Delete inside a long field (followed by tabbing or clicking out) would silently persist an empty value to the database with no undo. A `ConfirmDialog` now opens when a value-change would delete ≥50 characters AND ≥80% of the field's previous content. Cancel restores the original content; Confirm proceeds with the save. Normal trims and edits are unaffected.

## [8.1.15] - 2026-05-02

### Fixed
- **Finishing a post no longer leaves fields editable.** After clicking "Finish Post", the UI now switches to the completed-post view, selects the just-finished post in the dropdown, and sets all fields read-only. Previously, the view remained in the editable in-progress state, which caused the next new post to inherit the previous post's data.


## [8.1.14] - 2026-04-28

### Fixed
- **Post selector width reverted to 300 px.** The 220 px width introduced in v8.1.13 was too narrow; reverted to the original 300 px.
- **User and post dropdowns were editable.** Both combo boxes now set `inputElement.readOnly = true` on the client so users can only open the dropdown to select, not type into the field.
- **Slack notification link was a bare URL.** The "View" segment now uses Slack mrkdwn hyperlink format (`<URL|here>`) so "here" renders as a clickable link in Slack instead of a raw URL.

## [8.1.13] - 2026-04-28

### Added
- **Notify button in completed post view (Slack-enabled groups only).** A "Notify" button now appears next to "Copy Link" in the completed posts selector row. When clicked, it sends the same Slack activity notification as finishing a post (username, start/finish times, deep link). The button is hidden when Slack is not configured for the group, and disabled until a post is selected.

### Changed
- **Narrowed post selector width** in the completed posts header from 300 px to 220 px to reduce horizontal whitespace.
- **Refactored Slack/group-settings access through `VaadinPostPresenter`.** `PostView` no longer injects `SlackNotificationService` or `GroupSettingsService` directly; both are now delegated via the two new presenter methods `isSlackEnabled()` and `sendActivityNotification(Post)`, keeping the view layer free of backend service dependencies.

## [8.1.12] - 2026-04-28

### Fixed
- **Admin user not prompted to change temporary password on first login.** Added `"requiredActions": ["UPDATE_PASSWORD"]` to the admin user in `realm.json.tmpl`. Previously `"temporary": true` on the credential was set but Keycloak requires the explicit required action to enforce the change-password challenge in the OIDC login flow.
- **Forgot password disabled in provisioned realms.** Added `"resetPasswordAllowed"` to the realm template, controlled by whether SMTP credentials are supplied to the CLI. If `--smtp-user` and `--smtp-password` are provided, Keycloak's forgot-password flow is enabled and a `smtpServer` block (Mailgun, port 587, STARTTLS) is written into the realm JSON. If omitted, `resetPasswordAllowed` is `false` and no SMTP block is written.

## [8.1.11] - 2026-04-27

### Fixed
- **Uploads volume resolved to wrong path in multi-group deployments.** Changed the bind mount in `docker-compose.yml.tmpl` from `./uploads` to `./provision/{{GROUP_NAME}}/uploads` so Docker resolves it relative to the project root (`~/tnra/`), giving each group its own isolated uploads directory.
- **CLI provisioned `uploads/<group-name>/` instead of `uploads/`.** `ProvisionCommand` was creating an unnecessary sub-directory; corrected to create `provision/<group-name>/uploads/` directly.
- **Uploads directory owned by root, blocking writes by the app.** Added `docker-entrypoint.sh`: runs as root at container startup, chowns `/uploads` to `appuser`, then drops privileges via `runuser` before starting the JVM. Updated `Dockerfile` to use the entrypoint script instead of a static `USER appuser` directive.

## [8.1.10] - 2026-04-27

### Fixed
- **Missing `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KEYCLOAK_REDIRECT_URI` in compose template.** Without this property, Spring Security's default redirect URI used the container-internal hostname instead of the public domain, causing OAuth2 login callbacks to fail. Added `"{baseUrl}/login/oauth2/code/{registrationId}"` to the `environment:` block.
- **Per-group app container did not expose a host port.** The `PORT` variable from `groups.json` was printed to stdout during provisioning but never written into the template vars map, so `{{PORT}}` was unavailable when templates rendered. Reordered `ProvisionCommand` to call `registry.register()` before building the vars map, then added `PORT` to the map and a `ports: - "127.0.0.1:{{PORT}}:8080"` section to `docker-compose.yml.tmpl`.
- **OAuth2 login redirect loop with Cloudflare Tunnels (`missing_user_name_attribute`).** Spring Security could not determine the principal name after a successful Keycloak token exchange because `user-name-attribute: sub` was only defined in `application.yml` (local dev, not in the JAR). Added `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_KEYCLOAK_USER_NAME_ATTRIBUTE: "sub"` to `docker-compose.yml.tmpl` so production containers configure this property correctly.
- **Copy Link / Slack / email notification links resolved to `http://localhost:8080`.** `PostView`, `SlackNotificationServiceImpl`, and `ActivityNotificationRenderer` all inject `${tnra.app.base-url:http://localhost:8080}`. The compose template was setting `APP_BASE_URL`, which Spring's `SystemEnvironmentPropertySource` cannot map to `tnra.app.base-url` (it converts `tnra.app.base-url` → `TNRA_APP_BASE_URL`). Renamed the env var in `docker-compose.yml.tmpl` from `APP_BASE_URL` to `TNRA_APP_BASE_URL` so the property resolves correctly and public-facing URLs are used.
- **`INSTRUCTIONS.md` template had stale `env_file` reference.** Updated to reflect that all credentials are now embedded in the compose `environment` block.

## [8.1.9] - 2026-04-27

### Fixed
- **`ClientRegistrationRepository` not found on production startup (root cause).** The per-group `docker-compose.yml` used `env_file: .env`, but Docker Compose resolves `env_file` paths relative to the project directory (the first `-f` file's directory — `~/tnra/`), not relative to the compose file being loaded. This meant the container always received the shared infrastructure `.env` with empty `KEYCLOAK_CLIENT_ID=` and `KEYCLOAK_CLIENT_SECRET=`, causing Spring Security to reject the OAuth2 registration and skip auto-configuring `ClientRegistrationRepository`.
- **Fix: all credentials now embedded in `environment:` block.** The CLI template (`docker-compose.yml.tmpl`) no longer uses `env_file`. Per-group Keycloak registration properties are now set as direct Spring property overrides (`SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KEYCLOAK_*`) alongside the provider URI overrides that were already there. All other per-group values (DB credentials, Flyway settings, Vaadin mode, notify schedule) are also in the `environment:` block. The encryption master key uses Docker Compose variable interpolation (`${TNRA_ENCRYPTION_MASTER_KEY}`), read from `~/tnra/.env` when the command runs from that directory.
- **`env.tmpl` restored to local-dev-only purpose.** The generated `.env` file in `provision/<group-name>/` is for IDE development only, not loaded by the production docker-compose. Uses `localhost:3307` for the host-mapped MySQL port.
- **`build.context` corrected.** Changed from `../..` to `.` — Docker Compose resolves `build.context` relative to the project directory (first `-f` file), so `.` correctly references the project root where the `Dockerfile` lives.
- **PRODUCTION guides cleaned up.** Files stay in `provision/<group-name>/` locally and on the VPS (copied to `~/tnra/provision/`). All commands run from `~/tnra/` using `docker compose -f docker-compose.production.yml -f provision/<group-name>/docker-compose.yml`. Group container commands use `docker logs`/`docker restart` with the container name `tnra-<group-name>`. Client secret rotation instructions updated to edit the embedded `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KEYCLOAK_CLIENT_SECRET` in the group's `docker-compose.yml`.

## [8.1.8] - 2026-04-26

### Fixed
- **`ClientRegistrationRepository` not found on production startup.** The per-group `docker-compose.yml.tmpl` used `env_file: .env`, which resolved to the shared infrastructure `.env` (with empty `KEYCLOAK_CLIENT_ID`, `KEYCLOAK_CLIENT_SECRET`, `KEYCLOAK_ISSUER_URI`) when run from the tnra deployment directory. Spring Boot therefore saw empty OAuth2 registration properties and skipped auto-configuring `ClientRegistrationRepository`. Fixed by changing the env_file reference to `{{GROUP_NAME}}/.env` so each group's credentials live in a named subdirectory (`~/tnra/<group-name>/.env`) and can't be confused with the shared `.env`.
- **MySQL URL in per-group `.env` used host-mapped port 3307.** The app runs on the `tnra-production-shared` Docker network and connects to MySQL via the Docker-internal hostname `mysql:3306`. The localhost/port-mapped URL was only needed for direct admin access from the host and is not used by the app container. Template updated to use `mysql:3306` directly; the now-redundant `SPRING_DATASOURCE_URL` environment override in `docker-compose.yml.tmpl` was removed.
- **PRODUCTION guides updated** with consolidated Step 4/5 that copies the group's `.env`, injects the encryption master key, and stages both the env and docker-compose in the tnra deployment directory before launching.

## [8.1.7] - 2026-04-26

### Fixed
- **Production app startup failure (`BeanCreationException` for V8/V10 Flyway migrations).** CLI-generated per-group `.env` was missing `TNRA_ENCRYPTION_MASTER_KEY`, causing the Spring beans for `V8__EncryptExistingData` and `V10__EncryptEmojiData` to fail at startup with an unresolved `@Value`. The CLI's `env.tmpl` now includes a placeholder `TNRA_ENCRYPTION_MASTER_KEY=` with a warning comment; the operator must copy the value from the production `.env` before starting the app container.
- **Per-group app containers unable to reach MySQL/Keycloak.** CLI's `docker-compose.yml.tmpl` referenced the old external network name `tnra-shared`; updated to `tnra-production-shared` to match `docker-compose.production.yml`.
- **PRODUCTION guides updated.** Both `PRODUCTION.vps.md` and `PRODUCTION.cloudflare.md` now reference `tnra-production-shared` throughout and include an explicit new step (Step 6) instructing operators to fill in `TNRA_ENCRYPTION_MASTER_KEY` in the group's `.env` before deploying the app container.

## [8.1.6] - 2026-04-26
- **`docker-compose.production.yml` now has production mysql exposed port on 3308. changed shared network name to: `tnra-production-shared`. these changes are so as not to conflict with existing production config as the transition to the new architecture is made.

## [8.1.5] - 2026-04-26

### Fixed
- **`bootstrap.sh` MySQL password now masked.** The MySQL root password prompt was using `read -r` (which echoes input) instead of `prompt_secret()`. All other secret prompts were already correctly hidden.
- **Production containers renamed to avoid dev conflicts.** `docker-compose.production.yml` now uses `container_name: mysql-prod` and `container_name: keycloak-prod`, and sets `name: tnra-production` at the project level so Docker Compose scopes volumes as `tnra-production_mysql-db` and `tnra-production_keycloak-data`. This prevents name and volume collisions when dev containers are running on the same machine simultaneously. Service names (`mysql`, `keycloak`) are unchanged so per-group app containers continue to resolve them correctly on the `tnra-shared` network.

## [8.1.4] - 2026-04-26

### Added
- **`bootstrap.sh`** — interactive production setup script. Prompts for domain, MySQL root password, Keycloak admin credentials, encryption master key, and optional Cloudflare Tunnel token (auto-generating any you leave blank). Writes `.env`, starts MySQL and Keycloak (plus `cloudflared` when a token is provided), waits for MySQL health, and prints all generated credentials with next-step instructions.
- **`docker-compose.production.yml`** — minimal shared-services compose for production. MySQL has no default database and no init-script mount (all databases are provisioned by `tnra-cli`). Keycloak runs `start-dev` without `--import-realm` (realms are imported via the admin UI). `cloudflared` is gated behind `profiles: [cloudflare]`. Both services use `restart: unless-stopped`.

### Changed
- **Keycloak realm import flow.** Realm import during group provisioning now uses the Keycloak admin UI (realm dropdown → Create realm → Browse → select JSON → Create) instead of copying the file and restarting Keycloak.
- **`PRODUCTION.vps.md` and `PRODUCTION.cloudflare.md` updated.** Initial setup steps 5–7 (env vars, MySQL passwords, Keycloak credentials) replaced with a single `./bootstrap.sh` step. All `docker compose` commands in provisioning and helpful-commands sections updated to use `-f docker-compose.production.yml`.
- **`KEYCLOAK_HOSTNAME` added to `.env.template`** with a note to set it to `https://auth.<domain>` in production.

## [8.1.3] - 2026-04-26

### Changed
- **`PRODUCTION.md` renamed to `PRODUCTION.vps.md`.** Clarifies that the existing guide is specific to a VPS + Nginx + certbot deployment.
- **New `PRODUCTION.cloudflare.md` guide.** Complete standalone deployment guide for Cloudflare Tunnels: no SSL certificates, no open inbound port 443, no Nginx required. Covers tunnel creation, `cloudflared` Docker service, per-group public hostname routing via the Cloudflare dashboard, Cloudflare Access for Keycloak admin hardening, and simplified group provisioning (one dashboard click instead of cert + nginx site file).
- **MySQL initial setup steps added to both production guides.** Explicit steps to generate a strong `MYSQL_ROOT_PASSWORD` before first boot, and to immediately rotate the hardcoded dev password (`123456aA$`) on the `tnra` app user created by `init-local-user.sql`.
- **Keycloak initial setup steps added to both production guides.** `docker-compose.yml` now reads admin credentials from `${KEYCLOAK_ADMIN:-admin}` and `${KEYCLOAK_ADMIN_PASSWORD:-admin}` instead of hardcoded values. Guides include instructions to set a strong `KEYCLOAK_ADMIN_PASSWORD` before first boot and rotate the client secret after first boot.
- **`TNRA_ENCRYPTION_MASTER_KEY` added to `.env.template`** with generation command (`openssl rand -base64 32`) and a warning about key rotation.
- **`KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD`, `CLOUDFLARE_TUNNEL_TOKEN` added to `.env.template`.**
- **`PRODUCTION.vps.md` updated** to document all feature changes since v7.3.0: encryption at rest (V7–V10 migration path), Slack notifications, deep links, member deactivation, and Copy Link.

## [8.1.2] - 2026-04-26

### Added
- **Copy Link button in completed post view.** When a completed post is selected from the date dropdown, a "Copy Link" button (copy icon) appears to its right. Clicking it writes the post's encrypted deep-link URL to the clipboard via `navigator.clipboard` and shows a "Link copied to clipboard!" notification. The button is disabled until a post is selected, absent in the in-progress view, and pre-enabled when a post is loaded via deep link.
- **559 unit tests.** 10 new `PostViewTest` cases cover: button absent in in-progress view, present-but-disabled with no selection, enabled on selection, disabled on deselection, clipboard JS verified on click, pre-enabled for deep-linked posts, and four `buildPostUrl` variants (valid post, null post, null ID, trailing-slash base URL).

## [8.1.1] - 2026-04-26

### Added
- **Slack Part 1 — activity webhook notifications.** When a post is finished, a Slack incoming-webhook message is sent asynchronously via a dedicated `slackTaskExecutor` thread pool. The notification includes the user's display name, started/finished timestamps, and a tokenised deep-link URL. Sending is gated by two `GroupSettings` flags: `slackEnabled` and `slackWebhookUrl`; either being false/blank silently skips the notification.
- **`SlackNotificationService` / `SlackNotificationServiceImpl`.** New service encapsulates message construction (`buildMessage`) and delivery (`doPost`). The base URL is injected via `tnra.app.base-url` and has trailing slashes stripped at construction time.
- **549 unit tests.** New `SlackNotificationServiceImplTest` covers 12 scenarios: constructor URL normalisation, message formatting (full name, first-name-only, email fallback, "Someone" fallback), null start/finish dates, null post ID, mrkdwn injection escaping, skip-path early exits (disabled, null URL, blank URL), `doPost` SSRF rejection, and IOException logging.

### Security
- **SSRF guard on Slack webhook.** `doPost()` rejects any URL that does not begin with `https://hooks.slack.com/`, preventing a compromised `GroupSettings` record from redirecting notifications to an attacker-controlled server.
- **HTTPS enforcement.** Plain-`http://` Slack URLs are rejected by the same prefix check, ensuring credentials are never sent in cleartext.
- **Slack mrkdwn injection prevention.** `escapeSlack()` replaces `&`, `<`, and `>` with HTML entities in all user-controlled strings before they are embedded in the notification payload.
- **Encoded tokens in log messages.** `SlackNotificationServiceImpl` log lines now reference `postTokenService.encode(post.getId())` instead of the raw database primary key, preventing sequential ID exposure in application logs.
- **Null-user deep-link guard.** `PostView.initializeUser()` now falls through to the default in-progress post lookup when a deep-linked post has no associated user, rather than returning early with no user-visible feedback — consistent with all other error paths.

### Changed
- **`PostTokenServiceImpl` constant extraction.** The `"ENC:"` literal used as a ciphertext prefix is now a named constant `ENC_PREFIX`, eliminating the magic string.

## [8.1.0] - 2026-04-25

### Added
- **Encrypted post deep links.** Raw database IDs are no longer exposed in post URLs. A new `PostTokenService` encrypts each `Long` post ID using the existing AES-256-GCM DEK and encodes the result as URL-safe base64 (no `+`, `/`, or `=` padding). `PostView` now accepts `HasUrlParameter<String>` and decodes the token server-side before fetching the post; invalid or tampered tokens fall through to the default view with no information leaked. Both Slack notifications (`SlackNotificationServiceImpl`) and email notifications (`ActivityNotificationRenderer`) now generate tokenised URLs.
- **`PostTokenService` / `PostTokenServiceImpl`.** Standalone encode/decode service. Encode: `encrypt(id.toString())` → strip `ENC:` prefix → convert standard base64 to URL-safe base64url (no padding). Decode: reverse the base64url mapping → restore padding → prepend `ENC:` → `decrypt()` → `Long.parseLong()`. Any exception in this chain throws `IllegalArgumentException`.
- **542 unit tests.** 7 new `PostTokenServiceImplTest` tests cover padding strips, character substitution, round-trip, URL-safety, and two error paths. `PostViewTest` updated with 30 two-arg constructor calls and a new `testDeepLinkWithInvalidTokenFallsThroughToDefault` test.

### Security
- Sequential integer IDs no longer appear in Slack messages, email notifications, or browser URLs. Authenticated users cannot enumerate posts by incrementing a URL parameter.

## [8.0.3] - 2026-04-25

### Changed
- **Test coverage raised to 95.2%.** Extracted package-private methods from Vaadin grid column lambdas in `AdminView` and `ProfileView` so they can be unit tested directly. Moved `userService.getCurrentUser()` call in `MainView` into the `showAuthenticatedView()` try/catch block, fixing the error-fallback path. Added `MockedStatic<VaadinService>` + `MockedStatic<RouteConfiguration>` setup to `MainLayoutTest` so `RouterLink.setRoute()` resolves without a full Spring context.
- **512 unit tests** now cover all production code paths added across `AdminView`, `MainView`, `ProfileView`, `MainLayout`, and `PostServiceImpl`.

## [8.0.2] - 2026-04-24

### Changed
- **Spring `@Value` injection for Flyway migration master key.** `V8__EncryptExistingData` and `V10__EncryptEmojiData` now receive the master key via `@Value("${tnra.encryption.master-key}")` constructor injection instead of `System.getenv()`. Spring resolves the key at context load time, so a missing `TNRA_MASTER_KEY` env var fails fast on startup rather than mid-migration.

## [8.0.1] - 2026-04-24

### Added
- **Encrypt `stat_definition.emoji` column.** Extends AES-256-GCM encryption to the `emoji` field on `StatDefinition` (covers both global and personal stats via single-table inheritance). Flyway V9 widens the column to `TEXT`; V10 encrypts existing emoji values in-place. No information about a group's tracking categories is now visible in a compromised database.

## [8.0.0] - 2026-04-24

### Added
- **AES-256-GCM column encryption.** All sensitive post and stat data is now encrypted at rest:
  - 9 post text fields: `widwytk`, `kryptonite`, `what_and_when`, and all 6 best/worst category fields
  - 2 stat definition fields: `name`, `label`
  - 1 post stat value field: `stat_value`
- **Per-application DEK.** A 256-bit Data Encryption Key (DEK) is generated on first startup, encrypted with a master key, and stored in the new `encryption_keys` table. The master key is supplied via `TNRA_MASTER_KEY` env var (falls back to a dev default when absent).
- **Transparent JPA encryption.** `EncryptedStringConverter` and `EncryptedIntegerConverter` (`AttributeConverter`) apply AES-256-GCM automatically on read/write — application code is unchanged.
- **Flyway V7 schema migration.** Creates `encryption_keys` table, widens `stat_definition.name`/`label` and `post_stat_value.stat_value` to `TEXT`, drops the now-invalid unique index on `stat_definition.name`.
- **Flyway V8 data migration.** Java migration encrypts all existing plaintext values in-place (idempotent — skips rows already prefixed with `ENC:`).
- **In-memory name uniqueness checks.** Replaced DB-level `WHERE name = ?` queries (broken with random-IV ciphertext) with decrypt-and-compare streams in `AdminView` and `ProfileView`.

## [7.5.4] - 2026-04-23

- updated docker-compose.yml and default nginx template to remove old server config. Makes local dev from IDE easier

## [7.5.3] - 2026-04-21

### Added
- 71 new tests raising JaCoCo instruction coverage from 83.9% to 90.7%.
  - PostViewTest (15): pagination (next, previous, first, last, goToPage), finishPost success, updateFinishButtonState (4 states), generatePostLabel (4 variants), savePostChanges, page size selector.
  - AdminViewTest (8): member grid deactivate/reactivate/self branches, name column rendering, GTG set creation, refresh grid delegation.
  - AdminViewDialogTest (13): invite dialog (valid, invalid, empty, duplicate email), add stat dialog (success, duplicate, empty, null emoji), add pair dialog (render, valid pair, invalid pair, caller filtering).
  - MainLayoutUtilityTest (21): createTab, createDrawer (unauthenticated, authenticated, admin), openLogoutDialog, executeDirectLogout (CSRF paths, fallbacks), toggleTheme (both directions, persistence, null user, exception), applyTheme, onAttach.
  - Model tests (6): PostStatValue constructors/getters, PersonalStatDefinition constructors.
  - Utility tests (6): PostRenderer.utf8ToAscii, PostRenderer.formatDate, AppNotification success/error/info.

## [7.5.2] - 2026-04-20

### Fixed
- **REST API deactivation bypass.** API endpoints (`/api/v1/in_progress`, `/start_from_app`, `/finish_from_app`, etc.) now check active status via `resolveActiveUser()`. Deactivated users get 403 Forbidden instead of full API access.
- **Email case normalization.** Admin invite dialog normalizes email to lowercase before uniqueness check, matching `UserServiceImpl.inviteUser()` behavior.

## [7.5.1] - 2026-04-20

### Added
- **Member deactivation UI.** Admin Members tab shows all users (active first, then inactive) with Deactivate/Reactivate action buttons. Admins cannot deactivate themselves. Deactivated users are soft-deleted (post history preserved) and excluded from email notifications, post selectors, and Go-To-Guy pair assignments.
- **Deactivated user hard block.** Deactivated users see an error page after Keycloak auth: "Your account has been deactivated. Contact your group admin." No app access until reactivated.
- **`AppNotification` utility class.** Centralized notification display with consistent MIDDLE position, 3s success / 5s error duration, and LUMO theme variants. Replaces all `Notification.show()` calls across PostView, AdminView, ProfileView, and StatsView.
- `deactivateUser()`, `reactivateUser()`, and `getAllUsers()` methods on UserService.
- 5 new tests for deactivation, reactivation, active-check blocking, and getAllUsers delegation.

### Changed
- Moved Email Invitation Flow and Per-User Billing Integration from P1 to P2 in TODOS.md (require external service setup).
- Added P3 "Deactivated User Read-Only Mode" task to TODOS.md for future refinement.

### Fixed
- Notifications hidden behind nav drawer (AdminView email validation) now display at MIDDLE position.
- "New post started!" notification now appears (was silently lost with `Notification.show()`).

## [7.5.0] - 2026-04-20

### Added
- **Deep-linkable posts.** `/posts/{postId}` URL parameter loads a specific post directly. Works for own in-progress posts, own completed posts, and other group members' completed posts. Other users' in-progress posts are blocked with a notification.
- **Email notification deep links.** Activity notification emails now include a direct `/posts/{postId}` link instead of a generic homepage link. Clicking the link authenticates via Keycloak and lands on the specific post.
- **Post-login redirect.** Vaadin's `VaadinSavedRequestAwareAuthenticationSuccessHandler` preserves the original URL through the Keycloak OAuth2 flow, so unauthenticated deep link clicks land on the correct post after login.
- `getPostById()` method on `VaadinPostPresenter` for post lookup by ID.
- 8 new tests covering deep link routing: completed posts, own in-progress posts, other users' completed posts, blocked in-progress posts, post-not-found, null parameter default behavior.

### Changed
- **Local dev setup.** Added `nginx/sites/tnra-dev.conf` to route `tnra.dev.dogeared.dev` through nginx to the IDE on `host.docker.internal:8080`. Updated Keycloak realm with HTTPS redirect URIs for the new dev hostname.
- `ActivityNotificationRenderer` strips trailing slash from `baseUrl` and handles null post ID gracefully.
- Added `Normalize Notifications` task to TODOS.md (P1) for standardizing notification position, duration, and display pattern across all views.

## [7.4.3] - 2026-04-19

### Added
- 5 regression tests for `flushPendingValues` stat sync: card differs from DB, card matches DB (no-op), card cleared to null, multiple mismatches, null post safety. Added `setValueSilently()` to StatCard for simulating Vaadin event batching in tests.

## [7.4.2] - 2026-04-18

### Fixed
- **Finish Post fails with "stats - exercise" even after entering all stat values.** The stat value change events could arrive at the server out of order or be lost entirely due to Vaadin event batching, causing the database to be out of sync with the UI when finish validation runs. Now `flushPendingValues()` explicitly syncs all StatCard UI values to the database before finish validation, regardless of whether value change events fired. Also backported to v4.14.7.

## [7.4.1] - 2026-04-18

### Added
- 64 new tests raising JaCoCo instruction coverage from 70% to 83%.
  - ProfileView (28): phone formatting/validation/normalization, saveProfile, personal stat CRUD (add, move, archive, restore).
  - AdminView (16): global stat management, member invitation with email validation, validation error display.
  - MainLayout (10): dark mode cookie read/write, theme toggle, initial dark mode resolution, admin role detection.

## [7.4.0] - 2026-04-18

### Added
- **Admin user provisioning**: CLI now requires `--admin-email`, `--admin-first-name`, `--admin-last-name`. Generates a Keycloak user with temporary UUID password (must change on first login) and `seed-admin.sql` to insert the user into the app database.
- **MySQL init script** (`mysql/init-local-user.sql`): auto-creates the `tnra` database user matching `application.yml` defaults on first container start.
- **Nginx catch-all server block** returning 444 for unrecognized hostnames, preventing hostname enumeration.
- **Keycloak reverse proxy** at `auth.dev.dogeared.dev` via nginx, with `KC_HOSTNAME` set for consistent token issuer across browser and container access.
- **Placeholder image provisioning**: CLI creates `uploads/<group>/placeholder.png` during provisioning, copied from project root.
- **V6 migration**: converts `post.state` from TINYINT to VARCHAR for Hibernate 6 (enum default changed from ORDINAL to STRING).
- **Seinfeld demo users** in base Keycloak realm: Jerry (admin), Kramer, Elaine, George (member).
- 3 new profile image upload tests (regression + edge cases).

### Changed
- **`.env.template`** converted from shell `export` format to plain `KEY=VALUE` for Docker Compose compatibility. Organized by category with `MYSQL_ROOT_PASSWORD` as independent variable.
- **CLI `docker-compose.yml` template** uses `env_file` for credentials instead of hardcoding secrets. Docker-internal URLs for MySQL and Keycloak backend endpoints set as environment overrides.
- **CLI `.env` template** uses host-accessible URLs (`localhost:3307`, `https://auth.DOMAIN`) for IDE development.
- **CLI instructions template** covers both IDE dev (Step 4a) and Docker container (Step 4b) paths.
- **Nginx per-group template**: removed duplicate `map $http_upgrade` block (defined once in default config).
- **WebSocket upgrade headers** added to nginx localhost server block.
- **Keycloak base realm**: disabled self-registration, replaced `postLogoutRedirectUris` with Keycloak 26 `attributes` format.
- **V1 migration** made idempotent for pre-existing databases (conditionally adds `dark_mode` column).
- README rewritten for unified provisioning flow with group removal instructions.
- Local dev domain changed to `dev.dogeared.dev` (real TLD avoids browser cookie restrictions).

### Fixed
- **Profile image upload not persisting**: `processProfileImageUpload` stored the file on disk but never called `saveUser`, leaving `profile_image` NULL in database.
- **`MYSQL_ROOT_PASSWORD`** decoupled from `SPRING_DATASOURCE_PASSWORD` (were incorrectly shared).
- Dead env vars removed from server service (`MYSQL_DATABASE`, `MYSQL_HOST`, `MYSQL_PORT`).
- Per-group Docker compose build context set to `../..` (project root has the Dockerfile).

### Removed
- Old test accounts (`admin@tnra.local`, `member@tnra.local`) replaced by Seinfeld demo users.

## [7.3.0] - 2026-04-02

### Added
- **Provisioning CLI** for multi-group support. Run `java -jar tnra-cli.jar provision <group-name> --domain tnra.app` to generate all config files for a new group: Docker Compose, Keycloak realm, Nginx server block, MySQL init script, environment variables, and operator instructions.
- **Shared Docker network** (`tnra-shared`) so per-group containers can reach MySQL and Keycloak by hostname.
- **Per-group Nginx routing** via `nginx/sites/` directory with `include` directive for subdomain-based routing.
- **Group registry** (`groups.json.example`) tracks provisioned groups with auto-assigned ports.
- **CLI CI job** in GitHub Actions (`cli-test`) runs CLI tests on push and PR.
- Multi-group local development and production deployment docs in README.md and PRODUCTION.md.

### Changed
- `.env.template`: removed stale Okta vars, added Keycloak and Vaadin production mode vars.
- `.gitignore`: added `provision/` (CLI output) and `groups.json` (deployment state).

## [7.2.1] - 2026-04-02

### Changed
- Removed stale `VAADIN_SETUP.md` (content already covered by README.md, contained outdated redirect URI and debug logging info).
- Fixed auth config fallback reference from Okta to Keycloak in README.md.
- Added Branch 5 encryption plan to TODOS.md (app-level AES-256-GCM per-tenant keys, landing page with request access form).

## [7.2.0] - 2026-04-02

### Security
- **Keycloak logout now revokes the Keycloak session.** Previously, logout only cleared the Spring session. Clicking "Login" after logout would silently re-authenticate. Now uses `OidcClientInitiatedLogoutSuccessHandler` with `issuer-uri` for OIDC RP-Initiated Logout.
- **Narrowed Keycloak redirect URI** from wildcard `/*` to exact match `/login/oauth2/code/keycloak`, closing an open-redirect vulnerability.
- **Moved DEBUG logging to local profile.** Production no longer logs Spring Security tokens, OAuth2 headers, or PII. DEBUG levels are in `application-local.yml` only.
- **Session timeout reduced from 30 days to 24 hours.**

### Fixed
- `emailTaskExecutor` now uses `CallerRunsPolicy` instead of `AbortPolicy`. Emails are no longer silently dropped when the queue fills. Graceful shutdown waits up to 30 seconds for in-flight emails.
- Added `issuer-uri` to Keycloak provider config and `postLogoutRedirectUris` to realm export, enabling OIDC logout discovery.

### Added
- `application-local.yml.sample` for local-only DEBUG logging configuration.
- Test coverage section in `CLAUDE.md` (minimum: 60%, target: 80%).
- 23 new tests: `EmailServiceImplTest` (4), `PostServiceImplTest` (16), `NotFoundViewTest` (3).

## [7.1.1] - 2026-03-31

### Changed
- Consolidated 7 scattered markdown files (Dockerize, DatabaseSetup, HostingSetup, FILE_UPLOAD_SETUP, Vaadin_Cursor_Notes, SUBDOMAIN_SETUP, post-entity-diagram) into two comprehensive docs.
- **README.md** rewritten with architecture overview, entity model, three local development options (H2, MySQL, full Docker Compose), Keycloak setup, test instructions, Flyway migration reference, and project structure.
- **PRODUCTION.md** created with VPS provisioning, SSL certificate management, build/deploy workflow, systemd service setup, firewall rules, MySQL hardening, Keycloak hardening, and database migration from V1.

### Removed
- `Dockerize.md`, `DatabaseSetup.md`, `HostingSetup.md`, `FILE_UPLOAD_SETUP.md`, `Vaadin_Cursor_Notes.md`, `nginx/SUBDOMAIN_SETUP.md`, `post-entity-diagram.md`

## [7.1.0] - 2026-03-29

### Security
- **Admin view access control enforced**: non-admin users could access the Admin Dashboard by navigating directly to `/admin`. Replaced manual Spring Security filter chain with `VaadinSecurityConfigurer`, which enforces `@RolesAllowed` annotations on Vaadin views at the framework level.
- Custom "Page not found" view replaces default Vaadin error page that leaked all available route paths.
- Simplified role mapping to Keycloak-only `realm_access.roles` extraction, removing legacy Okta/Auth0/generic IdP fallback code.

### Fixed
- Daily Calls route changed from `/gtg` to `/daily-calls` to match the nav label. Bookmarks and direct URLs now work.

### Changed
- Added `@PermitAll` to StatsView, PostView, DailyCallsView, ProfileView (required by `VaadinSecurityConfigurer` — unannotated views are denied by default).
- Renamed `GTGView` to `DailyCallsView` to align class name with route and nav label.

## [7.0.0] - 2026-03-29

### Added
- **Personal stats**: members can create, archive, restore, and reorder their own stats from the Profile page. Personal stats appear after global stats in the post form and are visible to all group members on completed posts.
- SINGLE_TABLE JPA inheritance on StatDefinition with discriminator column (`scope = GLOBAL | PERSONAL`). PersonalStatDefinition extends StatDefinition with a user FK.
- Bidirectional name collision prevention: personal stat names can't match global stat names (active or archived). Admin can't create a global stat matching any active personal stat name. Restoring an archived personal stat is blocked if a global stat now has that name.
- Grace period for mid-post stat changes: stats created after a post was started are not required for that post.
- Completed posts derive their stat list from saved PostStatValue entries (shows the post author's stats, not the viewer's).
- Clear enabled/disabled styling for the Finish Post button (green accent when enabled, grayed out when disabled)
- Floating success notification after completing a post

### Fixed
- NPE in `Post.getStatValue()` when a PostStatValue exists but its value is null
- V5 migration: correct table name (`users` not `user`) and index name (`uk_stat_definition_name`)

### Changed
- All StatDefinitionRepository queries are now global-scoped (old unscoped queries deleted). Every call site in AdminView, PostServiceImpl, and VaadinPostPresenterImpl updated.
- `StatsView.createEmbedded()` now takes a User parameter to load personal stats
- `PostServiceImpl.ensureStats()` loads global + personal stats for the post's user
- Email unique constraint added via V5 migration (bundled from TODOS P0)
- Stat cards without emojis now render the same height as those with emojis

## [6.0.4] - 2026-03-29

### Changed
- Renamed "Go To Guy" menu item and view header to "Daily Calls"

## [6.0.3] - 2026-03-29

### Fixed
- **application.yml untracked from git**: credentials no longer committed to the public repo. Added `application.yml.sample` with placeholders for new developer setup.
- Updated README with copy-and-configure instructions for local development

## [6.0.2] - 2026-03-28

### Fixed
- **IDOR vulnerability**: POST /api/v1/in_progress now enforces ownership — authenticated users can only update their own in-progress post
- **Hardcoded DB password**: replaced with environment variable reference (no default, fails loud if unset)
- **Dockerfile runs as root**: added non-root `appuser` (UID 1001)
- **Keycloak SSL**: changed `sslRequired` from `none` to `external`
- Added `@JsonProperty(READ_ONLY)` on Post.id and Post.user to prevent mass-assignment via JSON

## [6.0.1] - 2026-03-27

### Added
- Custom Keycloak login theme matching TNRA's organic/grounded design system (warm linen background, forest green buttons, system sans-serif fonts)
- Docker volume for Keycloak data persistence between container restarts

## [6.0.0] - 2026-03-27

### Added
- Keycloak OIDC authentication replacing Okta (realm_access.roles extraction with flat claim fallback)
- Activity-only email notifications via ActivityNotificationRenderer (no post content in emails)
- Per-user notification preference (notifyNewPosts) with V4 Flyway migration
- Email notification toggle in ProfileView
- Admin-controlled member invitations (Members tab in AdminView with invite dialog)
- Local Keycloak development environment in Docker Compose with pre-configured tnra realm
- Spring @Async email sending with bounded ThreadPoolTaskExecutor (5 threads)
- P1 TODOs for email invitation flow, per-user billing, member deactivation

### Changed
- Auth provider: Okta → Keycloak (spring-boot-starter-oauth2-client, env var config)
- Email content policy: full post content → activity-only summaries (security policy)
- User creation: auto-creation on OIDC login disabled → admin must invite by email first
- Email kill switch moved into EmailServiceImpl (covers both Vaadin and API callers)
- First OIDC login populates name from claims if invited user has email-only record

### Removed
- okta-spring-boot-starter dependency
- Okta configuration from application.yml, docker-compose.yml, README, VAADIN_SETUP.md
- Auto-creation of user records on first OIDC login (replaced by admin invite)
- Raw ExecutorService in EmailServiceImpl (replaced by Spring @Async)

## [5.2.0] - 2026-03-27

### Added
- DESIGN.md — living design system documentation with color palette, typography, spacing, layout, and motion specs
- Inline `<style>` prepended to HTML head via AppShellConfigurator to prevent Vaadin/Lumo font flash

### Changed
- Complete color palette overhaul: forest green (#2D6A4F) primary, warm linen (#FDFBF7) backgrounds, dark goldenrod (#B8860B) accent
- Typography: all system sans-serif with weight-based heading hierarchy (700/600), replacing Inter + generic blue
- Lumo variables overridden in both light and dark mode (primary, error, success, text, font family, font sizes)
- Dark mode: warm brown-blacks (#1A1610) instead of cool blue-blacks
- Nav sizing: 64px navbar, 1rem drawer tabs, 1.5rem logo, 44px touch targets
- All inline `getStyle().set()` calls moved to external CSS classes
- All `LumoUtility` font/text classes replaced with custom CSS classes
- Monospace font: system monospace stack (ui-monospace, SF Mono, Menlo, Consolas)

## [5.1.0] - 2026-03-27

### Added
- Admin "Stats Config" tab for managing stat definitions (add, archive, restore, reorder)
- Up/down arrow buttons for reordering active stats
- Soft-delete (archive) for stats with "at least one active stat" validation
- Restore button for archived stats (appends to end of active list)
- Add Stat dialog with name, label, emoji fields and duplicate name validation
- Archived stats shown greyed with badge in the admin list

### Changed
- Stat card control buttons bumped from 34px to 44px for WCAG touch target compliance

## [5.0.0] - 2026-03-27

### Added
- Dynamic `StatDefinition` model replacing hardcoded 7-field Stats embeddable
- `PostStatValue` join table for per-post stat values
- V3 Flyway migration: creates new tables, seeds default stats, migrates existing data, drops old columns
- `StatDefinitionRepository` and `PostStatValueRepository` for stat management
- `Post.getStatValue(name)` and `Post.setStatValue(def, value)` convenience methods
- Production migration plan document (`MIGRATION-V3-STATS.md`)

### Changed
- `Post` entity: `@Embedded Stats` replaced with `@OneToMany PostStatValue` relationship
- `PostService`: `replaceStats()`/`updateCompleteStats()` replaced with `updateStatValue()`
- `VaadinPostPresenter`: new `updateStatValue()` and `getActiveStatDefinitions()` methods
- `StatsView` renders dynamically from active `StatDefinition` entries
- `EMailPostRenderer` renders stats dynamically from `PostStatValue` list
- `Post.toString()` formats stats dynamically
- `.gitignore`: Flyway migration SQL files now explicitly allowed

### Removed
- `Stats` embeddable class (replaced by dynamic model)
- `CommandParser` and `Command` model classes (dead Slack code from Branch 1)
- `replaceStats()` and `updateCompleteStats()` from PostService interface

## [4.15.0] - 2026-03-26

### Added
- Flyway versioned database migrations replacing Hibernate `ddl-auto: update`
- V1 baseline migration capturing existing schema
- V2 migration making Slack columns nullable and dropping PQ token columns
- `getUserDisplayName()` helper decoupling error messages from Slack usernames
- Branch-by-branch deployment guide in README

### Removed
- Slack integration (slash commands, broadcast channel, API service, renderers)
- PQ metrics feature (controller, service, renderer, scheduled refresh)
- SMS/text notifications (carrier email-to-text via Mailgun)
- Dead `findBySlackUserId`/`findBySlackUsername` repository methods
- PQ token fields from User entity (`pqAccessToken`, `pqRefreshToken`)

### Changed
- `ddl-auto` switched from `update` to `validate` (schema changes now via Flyway only)
- Security config: removed public access to Slack API and PQ endpoints
- docker-compose: added Flyway env vars, removed Slack/PQ/SMS env vars
- README rewritten with local dev, Flyway, and production deployment docs

### Fixed
- Pre-existing AdminViewTest Vaadin UI context failure for notification display
- `getUserDisplayName()` handles blank strings, not just null

## [4.14.6] - 2026-03-17

### Fixed
- AppLayout nav and post header spacing on mobile

## [4.14.5] - 2026-03-14

### Changed
- Raised test coverage above 80%
- Updated badge references in README

## [4.14.4] - 2026-03-13

### Changed
- Simplified badge commit workflow in CI

## [4.14.3] - 2026-03-13

### Changed
- Refactored AdminView to use VaadinAdminPresenter pattern (MVP)

## [4.14.2] - 2026-03-12

### Fixed
- Replaced deprecated Vaadin MemoryBuffer upload usage

## [4.14.1] - 2026-03-12

### Changed
- Themed logout confirmation dialog for light and dark mode
- Submit logout directly from themed dialog

## [4.14.0] - 2026-03-12

### Added
- Build info tab in AdminView (Git tag, commit, branch, versions, build time)

## [4.13.4] - 2026-03-12

### Changed
- Updated Vaadin to latest version

## [4.13.3] - 2026-03-12

### Changed
- Updated Java to 21 in Dockerfile

## [4.13.2] - 2026-03-12

### Fixed
- Generated badge filenames and JaCoCo badge path

## [4.13.1] - 2026-03-11

### Added
- Tests passing and coverage badges in README
- Focused tests to raise coverage

## [4.13.0] - 2026-03-11

### Added
- Configurable login route via `AuthNavigationService`
- Login CTA on main view
- PR test workflow in GitHub Actions
- Auth navigation documentation in README

## [4.12.0] - 2026-03-11

### Added
- Modern UI theme with light/dark mode toggle
- Typography-driven hierarchy for post page
- TNRA logo in header next to hamburger menu

### Changed
- Comprehensive Lumo variable overrides for dark mode contrast
- Post page redesigned with input improvements

### Fixed
- Dark mode toggle to set theme attribute on html element
- PQ auth flow hardened and main view resiliency improved

## [4.11.0] - 2026-02-25

### Changed
- Updated Spring Boot version
- Updated Vaadin version for security fix

### Added
- Database setup documentation
- Utilities to recreate post records from emails

## [4.10.1] - 2025-12-06

### Fixed
- Docker Compose binds only to localhost, uses password env var

## [4.10.0] - 2025-11-09

### Added
- User selector dropdown to view other members' previous posts

## [4.9.0] - 2025-11-08

### Added
- Go To Guy (GTG) call chain management in admin
- Tabbed admin interface
- Groups claim extraction for admin role authorization

## [4.8.1] - 2025-08-11

### Added
- Vaadin component test coverage raised to 80%

## [4.8.0] - 2025-08-10

### Changed
- Refactored VaadinPostService to VaadinPostPresenter (MVP pattern)
- Moved presenter into `vaadin/presenter` package

## [4.7.1] - 2025-08-07

### Fixed
- Made uploads folder a Docker volume for persistence

## [4.7.0] - 2025-08-05

### Added
- Sticky header for PostView
- Email and Slack services made optional (configurable, true by default)

### Changed
- Finish button moved to bottom of post form
- Set timezone to UTC by default
- Optimized imports across the project

### Fixed
- Clear currentPost before clearing form to prevent cascade write to DB

## [4.6.0] - 2025-07-27

### Changed
- Refactored PostView to use Vaadin Binder for all fields (replacing manual syncing)

## [4.5] - 2025-07-23

### Fixed
- Times displayed in local timezone using browser utilities

## [4.4] - 2025-07-23

### Fixed
- Null stats values now properly written to database
- Centralized date utilities for local timezone display

## [4.3] - 2025-07-22

### Changed
- Refactored PostView for better mode rendering (in-progress vs completed)
- Moved start time out of StatsView onto PostView
- GTGView shows dates in local timezone

### Fixed
- Stats bug with updates on embedded view and persisting nulls

## [4.2] - 2025-07-18

### Added
- Profile view with phone number validation and image upload
- GTG (call chain) view
- Pagination controls for completed posts
- Post form with auto-sync to database
- StatsView as embeddable component in PostView

### Changed
- All styles externalized from Java code into CSS files
- ErrorView refactored to use external CSS

### Fixed
- Start new post button clears dropdown and form data
- Read-only toggle handled automatically in StatsView

## [4.1] - 2025-07-18

### Changed
- Updated Docker, Nginx, and app configuration for production deployment

## [4.0] - 2025-07-15

### Added
- Vaadin Flow frontend (replacing Vue.js)
- OAuth2/OIDC authentication with Okta
- Post creation and viewing
- Stats tracking with increment/decrement controls
- Hamburger menu navigation
- StatsView with stat cards

### Removed
- Vue.js frontend components and frontend build from pom.xml

## [3.1] - 2024-11-24

### Changed
- Updated Maven wrapper

## [3.0] - 2024-11-24

### Changed
- Upgraded to Spring Boot 3.x
- Updated User entity for JPA compatibility
- Added Hibernate validator
- Migrated from Heroku to Vultr VPS deployment

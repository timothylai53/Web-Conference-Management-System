# ScholarSync Style A Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every ScholarSync page the Style A look from one shared set of tokens and `ui-` classes, page by page, without breaking any test.

**Architecture:** Tokens and shared classes live in `frontend/src/styles.css`. A spec that imports each converted page's CSS as text fails on any raw colour, and it is each page task's failing test. Pages are converted in 7 pieces, each piece on its own branch, merged `--no-ff` into main and pushed.

**Tech Stack:** Angular 21 standalone, Vitest via `@angular/build:unit-test`, plain CSS, Material Icons font (already loaded).

**Spec:** `docs/superpowers/specs/2027-01-02-style-a-redesign-design.md`. Sections 5–7 of the spec hold the token values, the shared classes and the 12 page rules. Tasks refer to them rather than repeat them.

## Global Constraints

- No new npm dependencies; no Material theme file; no Tailwind.
- Don't touch `docker-compose.yml`, either Dockerfile, `Jenkinsfile` or `.env`.
- Don't change button texts, input `name`s or ids, or the classes listed in spec section 3 (or update their tests in the same commit).
- No `alert()`; ESLint template accessibility rules are errors.
- Every commit ends with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`; author email `212600677+timothylai53@users.noreply.github.com`.
- One branch per piece (`style/p1-foundation` … `style/p7-cleanup`). Before merging, check `main == origin/main`; merge `--no-ff`, push, delete the branch.
- Each piece ends with: `npx ng test --watch=false`, `npm run lint` and `npx ng build` green; `docs/test-report.md` counts and rows updated.
- The worktree has no `frontend/node_modules`: use a junction to the main checkout's copy and remove it with `cmd /c rmdir frontend\node_modules` at the very end.
- Browser checks: the Docker check stack (`confease-check`) belongs to another session. Only the method used before is allowed: stop just its frontend container, run `npx ng serve` on 4200 against its backend on 8080 (CORS allows only localhost:4200), then start that container again and stop `ng serve`. Log in with the seed accounts from README "Demo accounts". If the stack isn't running, skip the browser check and say so.

## Review Focus

1. **Long text in table cells** (long paper titles, emails): cells must wrap or ellipsize, and the table scrolls inside `.ui-table-wrap` on phones instead of widening the page. Each page task's browser check at 375 px covers this.
2. **Unknown or oddly cased status values** (`Under Review`, `UNDER_REVIEW`, `null`): `statusTone` must normalise them and fall back to `neutral`, not crash or show nothing. Task 1 pins this.
3. **Phone menu left open after navigating**: clicking a link or pressing Escape must close it. Task 4 pins this.
4. **Logged-out header on a phone**: no menu button, because there are no links to show; "Sign In" stays visible. Task 4 pins this.
5. **Focus visibility on dark surfaces** (header, hero): the focus ring must be visible on navy too, so use `--color-primary-soft` there. Browser check in Tasks 4 and 17.

---

## Piece 1: Shared styles, shell, header, footer (branch `style/p1-foundation`)

### Task 1: `statusTone`

**Files:** Modify `frontend/src/app/shared/status.ts`; Test `frontend/src/app/shared/status.spec.ts`

**Interfaces:** Produces `export type Tone = 'success' | 'warning' | 'danger' | 'info' | 'neutral';` and `export function statusTone(value: string | null | undefined): Tone`.

- [ ] **Step 1: failing tests** in `status.spec.ts`, `describe('statusTone')`:
  - `it('maps stored statuses to a tone')`:
    - success: `accepted`, `reviewed`, `paid`, `sent`, `ongoing`, `approved`, `accept`
    - warning: `under_review`, `pending`, `queued`, `minor_revision`, `major_revision`
    - danger: `rejected`, `conflict`, `failed`, `cancelled`, `reject`
    - info: `submitted`, `upcoming`
    - neutral: `completed`
  - `it('ignores case and spaces')`: `statusTone('Under Review')`, `statusTone('UNDER_REVIEW')` and `statusTone(' under-review ')` all return `'warning'`.
  - `it('falls back to neutral')`: `statusTone(null)`, `statusTone(undefined)`, `statusTone('')` and `statusTone('archived')` return `'neutral'`.
- [ ] **Step 2:** `npx ng test --watch=false --include src/app/shared/status.spec.ts`. Expected: FAIL, `statusTone` is not exported.
- [ ] **Step 3:** Implement with a `Record<string, Tone>` lookup over `normalise(value)`. The stored values come from `01-cms_create.sql`: conference upcoming/ongoing/completed; paper; assignment; recommendation; email; payment and invoice pending/paid/failed/cancelled. Reviewer applications are pending/approved/rejected.
- [ ] **Step 4:** Same command. Expected: PASS.

### Task 2: Raw-colour check

**Files:** Create `frontend/src/css-text.d.ts` and `frontend/src/app/no-raw-colours.spec.ts`

**Interfaces:**
- Produces `rawColours(css: string): string[]`, exported from the spec file. It returns each offending declaration value.
- Produces the `CONVERTED` list: `{ name: string; css: string }[]`, one entry per file, filled by `import x from '<path>.css' with { loader: 'text' };`. Later tasks append to it; that append is their failing test.

- [ ] **Step 1:** `css-text.d.ts`: `declare module '*.css' { const content: string; export default content; }`.
- [ ] **Step 2: failing test** `describe('rawColours')`:
  - `rawColours('a{color:#fff}')` equals `['#fff']`
  - `rawColours('a{background:rgba(0,0,0,.1)}')` has length 1
  - `rawColours('a{border:1px solid white}')` has length 1
  - `rawColours('a{white-space:nowrap;color:var(--color-ink);background:transparent;fill:currentColor}')` equals `[]`
  - `rawColours('/* #fff */ a{color:var(--x)}')` equals `[]`
- [ ] **Step 3:** Run `npx ng test --watch=false --include src/app/no-raw-colours.spec.ts`. Expected: FAIL.
- [ ] **Step 4:** Implement. Strip `/* */` comments, then test each declaration value (the text between `:` and `;` or `}` inside a block) against `/#[0-9a-f]{3,8}\b/i`, `/\b(rgb|rgba|hsl|hsla)\(/i` and the whole words `white|black|red|blue|green|gray|grey|navy|orange|yellow|purple|pink|silver`.
- [ ] **Step 5:** Add `describe('converted pages use only tokens')` with `it.each(CONVERTED)('$name', ({ css }) => expect(rawColours(css)).toEqual([]))`. Start `CONVERTED` with `app/app.css`. Run: FAIL, because `app.css` has a `:root` block of rgb values.

### Task 3: Tokens, shared classes, shell

**Files:** Modify `frontend/src/styles.css` and `frontend/src/app/app.css`

**Interfaces:** Produces every custom property and `ui-` class in spec sections 5 and 6, with the names exactly as written there. Also produces the spacing tokens `--space-1`…`--space-7` (4/8/12/16/24/32/64 px); the radius tokens `--radius-input: 6px`, `--radius-card: 12px`, `--radius-dialog: 16px`, `--radius-pill: 9999px`; the shadow tokens `--shadow-card` and `--shadow-float`; and the tone tokens `--tone-{success|warning|danger|info|neutral}-{bg|fg|border}`, plus `--color-danger-solid: #c0183d`.

- [ ] **Step 1:** Delete the `:root` block in `app.css`, which nothing reads once `styles.css` owns the tokens; `grep -r "primary-navy\|text-light" src/app` to confirm. Replace its `min-height` comment hack with flex only. Run the Task 2 spec: PASS.
- [ ] **Step 2:** In `styles.css`, add the tokens and the `ui-` classes. Body: background `--color-canvas-soft`, colour `--color-ink`, 15 px/1.5 Inter 400. Add the global `:focus-visible` ring. Restyle `.form-error` and `.form-success` with the tone tokens. Keep the old variables (`--accent-*`, `--primary-navy`, …) until Task 21.
- [ ] **Step 3:** Run the full suite, lint and build. Expected: all green, same counts plus Tasks 1–2.

### Task 4: Header and phone menu

**Files:** Modify `frontend/src/app/layout/header/header.component.{ts,html,css,spec.ts}`

**Interfaces:** Produces `menuOpen: boolean`, `toggleMenu(): void` and `closeMenu(): void` on `HeaderComponent`; the nav element gets `id="main-nav"`.

- [ ] **Step 1: failing tests** in `header.component.spec.ts`:
  - `it('opens and closes the menu from its button')`: as Author, `button[aria-controls="main-nav"]` has `aria-expanded="false"`. After a click, it is `"true"` and `#main-nav` has class `open`. A second click makes it `"false"` again.
  - `it('closes the menu after choosing a page')`: open it, click the first `#main-nav a`, then `detectChanges`. `aria-expanded` is `"false"`.
  - `it('closes the menu on Escape')`: open it, dispatch `new KeyboardEvent('keydown', { key: 'Escape' })` on `document`. It closes.
  - `it('has no menu button for visitors')`: logged out, there is no `button[aria-controls="main-nav"]`, and `a[href="/auth"]` is present.
  - `it('labels the logout button')`: as Author, the logout button has `aria-label="Logout"`.
- [ ] **Step 2:** Run the header spec. Expected: 5 FAIL.
- [ ] **Step 3:** Implement:
  - The menu button shows only below 900 px (CSS). It uses the Material Icons `menu` / `close` glyphs and has `aria-label="Menu"`.
  - Each nav link gets `(click)="closeMenu()"`, and `@HostListener('document:keydown.escape')` calls `closeMenu()`.
  - The logout button's text becomes `<span class="material-icons" aria-hidden="true">logout</span>`, with `aria-label="Logout"` and `title="Logout"`.
  - Restyle `header.component.css` with tokens only (spec section 5, App shell). Below 900 px, `#main-nav.open` is a vertical list under the header. Delete the `::before { content: '•' }` rule.
  - Append `layout/header/header.component.css` to `CONVERTED`.
- [ ] **Step 4:** Header spec and colour spec PASS. Full suite green.
- [ ] **Step 5:** Browser check at 1280 and 375 px as Author, Admin and logged out: the menu opens and closes, and focus is visible on navy.

### Task 5: Footer

**Files:** Create `frontend/src/app/layout/footer/footer.component.css`; Modify `footer.component.ts`

- [ ] **Step 1:** Append `layout/footer/footer.component.css` to `CONVERTED` (the file doesn't exist yet, so the build fails). Create the file by moving the `styles: [...]` contents over, then switch the component to `styleUrl`. The colour spec FAILS, listing the old colours.
- [ ] **Step 2:** Restyle with tokens: navy background, `--color-on-dark-muted` text. Content and links unchanged. Colour spec PASS.
- [ ] **Step 3:** Pages that relied on the old dark body: browser-check every route once. Give any page that now looks broken (expected: `admin-dashboard`) its old dark background in its own CSS, marked `/* temporary until piece N */`. That marker is removed in that page's task.
- [ ] **Step 4:** Full suite, lint and build. Update `docs/test-report.md`. Commit. Merge piece 1.

## Pieces 2–6: page conversion

Every page task below has the same five steps. Its **Files** line and notes are what differ.

- [ ] **Step 1 (red):** append the task's CSS file(s) to `CONVERTED`; run the colour spec. Expected: FAIL, listing that page's raw colours.
- [ ] **Step 2:** Convert the template to the shared pieces (spec section 6) and cut the page CSS down to page-only layout, using tokens only. Meet all 12 rules of spec section 7. Statuses render as `<span class="ui-badge" [class]="'ui-badge ui-badge-' + tone(x)">{{ label }}</span>`, with the component exposing `tone = statusTone`. Delete dead selectors and the Tailwind-style class names.
- [ ] **Step 3 (green):** colour spec PASS; the page's own spec PASS, unchanged unless a listed class had to move, in which case the spec is updated in this commit.
- [ ] **Step 4:** full suite, lint and build green. Browser check at 1280 and 375 px with seed data as the page's role (no sideways page scroll; tables scroll inside their wrapper; focus visible).
- [ ] **Step 5:** commit on the piece branch. After the piece's last task: update `docs/test-report.md`, commit, merge the piece.

### Piece 2 (branch `style/p2-author`)
- **Task 7: Paper submission.** `paper-submission/paper-submission-material.css` and `paper-submission.html`. Restyle Material (`mat-table`, `mat-stepper`, `mat-card`) through this CSS. Keep the E2E ids, `select[name='conference_id']`, "Next", "Submit Paper" and `.error-banner`.
- **Task 8: Registration and payment.** `registration-payment/registration-payment.component.{css,html}`. Money uses `.ui-num`.

### Piece 3 (branch `style/p3-reviewer`)
- **Task 9: Review shell and dashboard.** `review-execution/review-execution.css`, `reviewer-dashboard/reviewer-dashboard.{css,html}`. The white box over the dark background goes; the Review button becomes `ui-btn ui-btn-primary ui-btn-sm`.
- **Task 10: Grading.** `review-execution/grading/grading.{css,html}`.
- **Task 11: Discussion.** `review-execution/discussion/discussion.{css,html}`.

### Piece 4 (branch `style/p4-chair`)
- **Task 12: Conferences.** `conference/conference.css`, `conference.html`, `conference-form.html` (the form shares the CSS). Keep `.conf-title`, `.modal-backdrop`, `.btn-cancel` and `[role="dialog"]`.
- **Task 13: Tracks.** `tracks/tracks.css`, `tracks.html`, `track-form.html`.
- **Task 14: Review setup.** `review-setup/review-setup.component.{css,html}`.
- **Task 15: Scheduling.** `scheduling-program/schedule-view/schedule-view.component.css` (shared by room-manager and session-creator) and the three templates.

### Piece 5 (branch `style/p5-admin`)
- **Task 16: Admin dashboard.** `admin-dashboard/admin-dashboard.{css,html}`.
  - Remove the stray `<html>`, `<head>` and `<body>` and the `unpkg.com/lucide@latest` script.
  - The `data-lucide` icons become Material Icons.
  - Stat cards become `ui-stat stat-card`, keeping `.stat-value`, `.stat-label` and `.stats-grid`.
  - The panels keep `.notifications-panel`, `.notification`, `.email-logs-panel`, `.email-sent`, `.email-failed` and `.activity-logs-panel`; email status uses `.ui-badge`.
  - Remove the piece 1 temporary dark background.

### Piece 6 (branch `style/p6-public`)
- **Task 17: Home.** `landing/landing.component.{css,html}`.
  - Navy hero band with no `backdrop-filter`. The floating cards become solid white with `--shadow-float`, and the float animation keeps its reduced-motion rule.
  - Emoji become Material Icons.
  - "How it works" becomes a canvas-soft section. Keep "Get Started".
- **Task 18: Login.** `auth/auth.{css,html}`: a centred `ui-card`, max 440 px. Keep all E2E names and the texts "Sign In", "Create Account" and "Create an account".
- **Task 19: Reviewer sign-up and profile.** `reviewer-registration/*.{css,html}` and `user-profile/user-profile.{css,html}`.
- **Task 20: Lighthouse.** Run it (mobile and desktop) on `/`, `/auth` and `/conference` against a production build, following `docs/accessibility.md` "Re-running it". Accessibility must be 100; fix anything below. Update the scores in `docs/accessibility.md`, mark the blur item resolved and replace the report files in `docs/lighthouse/`. If Lighthouse isn't available without a download, skip this task and say so in the report.

## Piece 7: Clean-up and screenshots (branch `style/p7-cleanup`)

### Task 21: Remove old variables and font weights
- [ ] `grep -rn "var(--accent-\|var(--primary-navy\|var(--secondary-navy\|var(--text-light\|var(--text-muted\|var(--card-bg\|var(--border-color\|var(--text-dark\|var(--success-green\|var(--warning-yellow\|var(--error-red" frontend/src` returns nothing. Then delete those definitions from `styles.css`.
- [ ] `grep -rhoE "font-weight:\s*[0-9]+" frontend/src | sort -u`; trim the Inter request in `index.html` to the weights still used.
- [ ] Full suite, lint and build green.

### Task 22: README screenshots
- [ ] With the browser method from Global Constraints, capture at 1600 px wide with seed data: home, login, admin dashboard, conferences, paper submissions, registration, reviewer dashboard, grading, schedule, review setup. Save them as `docs/screenshots/style-a-<page>.png`.
- [ ] Update the image paths in `README.md` (the top gallery and the "Screenshots" table rows whose page was captured). Leave rows whose page wasn't captured alone. Don't delete the old images that the pipeline and deployment sections use.
- [ ] Update `docs/test-report.md`; commit; merge piece 7; remove the `node_modules` junction; write a hand-over note in the shared notes folder.

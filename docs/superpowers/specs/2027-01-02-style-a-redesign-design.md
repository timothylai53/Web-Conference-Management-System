# ScholarSync redesign: Style A (Stripe-inspired)

Status: draft for approval, 2027-01-02.

## 1. Intent

Today every page styles itself. About 7,900 lines of CSS across 17 page stylesheets, mostly hand-typed colours, give ScholarSync three looks at once: a dark navy shell (header, footer, admin dashboard), light pages (Paper Submissions, Registration), and light boxes floating on the dark background (reviewer dashboard, which also runs into the footer). The same table, button or status badge looks different on every page.

The owner picked **Style A** from five previews: a Stripe-inspired look with a deep navy header and footer, one indigo accent colour, and airy light working pages (the preview is in the conversation of 2027-01-02). The aim is for ScholarSync to look like one polished product on every role's pages (author, reviewer, chair, admin and public), and to stay that way when pages are added later.

The owner didn't say who the audience is. This design assumes everyday use by all roles, plus fresh README screenshots at the end.

## 2. Goals, non-goals, anti-goals

**Goals**
- One look on every page: the Style A colours, type, spacing and corners, defined once in `frontend/src/styles.css`.
- A small set of shared pieces (page title, card, table, buttons, status badge, form fields, messages, stat card, dialog) that every page uses instead of styling its own.
- Page stylesheets keep only layout that is unique to that page.
- Every page usable on a phone (375 px wide), including the header navigation.
- Accessibility stays at Lighthouse 100 on the public pages. Text contrast is at least 4.5:1, and large text and control borders at least 3:1.
- The glitches found during review are fixed: the blue-on-blue Review button, the emoji icons, the admin dashboard's missing icons, and the frosted-glass blur that slows the home page.

**Non-goals**
- No wording changes. Button texts, labels and headings stay as they are (the E2E tests click buttons by their text).
- No new features, no change to flows, steps or form fields, and no backend changes.
- No dark mode.
- No new dependencies: no Tailwind, no Angular Material theme file, no icon library beyond the Material Icons font already loaded in `index.html`.
- No changes to sinrou's Docker files (`docker-compose.yml`, both Dockerfiles, `Jenkinsfile`, `.env`).

**Anti-goals** (failure even if it "works")
- A colour swap that leaves per-page styling in place, so the pages drift apart again.
- Any unit or E2E test broken without being updated in the same branch.
- A page that looks worse or breaks on a phone.
- An accessibility score lower than today's.

## 3. Constraints

- Angular 21 standalone components with emulated view encapsulation. Global classes in `styles.css` reach every component. Component CSS wins over a global class of the same name, so shared classes use a `ui-` prefix to avoid clashing with page classes during the migration.
- Angular Material 21 is installed and used by Paper Submissions (`mat-table`, `mat-stepper`, `mat-card`, `mat-icon`) and the reviewer dashboard and grading pages. No Material theme is loaded (`angular.json` styles = `src/styles.css` only). Those pages get their look from their own override CSS, and they will keep doing so, rewritten to use the tokens.
- Inter is already loaded from Google Fonts (weights 300–700), along with the Material Icons font.
- Tests rely on these. Keep them, or change the test in the same branch and say so in the commit:
  - Unit specs query `[role="alert"]`, `[role="status"]`, `[role="dialog"]`, `.form-error`, and these classes: `.stat-card`, `.stat-value`, `.stat-label`, `.stats-grid`, `.notifications-panel`, `.notification`, `.email-logs-panel`, `.email-sent`, `.email-failed`, `.activity-logs-panel`, `.conf-title`, `.modal-backdrop`, `.btn-cancel`, `.message`. Shared `ui-` classes can be added next to these.
  - E2E (`backend/src/test/.../e2e`) clicks the button texts "Get Started", "Sign In", "Create Account", "Create an account", "Next", "Submit Paper", "Logout"/"Sign Out". It fills inputs by `name` (`email`, `password`, `fName`, `lName`, `regEmail`, `regPass`, `aff`, `cnt`, `conference_id`) and by id (`#paper-title`, `#paper-abstractText`, `#paper-track-id`, `#paper-first-name-0`, `#paper-last-name-0`, `#paper-email-0`, `#paper-affiliation-0`). It also reads `.error-banner`.
- ESLint template accessibility rules are errors, and `alert()` is a lint error.
- House rules: failing test first wherever there is behaviour; one branch per piece; merge `--no-ff` into main and push after checking main == origin/main; delete the branch.
- The Docker check stack (project `confease-check`, ports 8080/4200/3317) belongs to another session: don't rebuild it. The backend's CORS allows only `http://localhost:4200`.

## 4. Approaches

1. **Shared styles first, then move pages over one at a time.** *Chosen.* Define the tokens and shared pieces once, then convert pages piece by piece, deleting their hand-typed styling. It's slower to show visible change at first. In exchange, each later page is quicker, and pages can't drift because they all read from one place.
2. **Recolour each page's stylesheet in place.** This gives the fastest visible change, but it keeps all 7,900 lines and the dozen different table styles. The drift returns with the next page someone adds. Rejected: it's the first anti-goal.
3. **Rebuild every page with Angular Material components, themed to Style A.** Material is already installed. But most templates and tests would need rewriting, and Material's look (ripples, underlined fields) works against Style A's clean feel. Rejected: the most work for a worse match.

The owner left the how to the builder; approach 1 was stated in the conversation and not objected to.

## 5. The look

### Colours (CSS custom properties on `:root` in `styles.css`)

| Token | Value | Use |
|---|---|---|
| `--color-navy` | `#1c1e54` | Header, footer, home page hero |
| `--color-ink` | `#0d253d` | Body text, headings |
| `--color-ink-2` | `#273951` | Secondary text on white |
| `--color-muted` | `#5f6f88` | Helper text, captions, table header labels (darkened from `#64748d`, which was 4.49:1 on `--color-canvas-soft`) |
| `--color-canvas` | `#ffffff` | Cards, tables, inputs |
| `--color-canvas-soft` | `#f6f9fc` | Page background, table header row, row hover |
| `--color-hairline` | `#e3e8ee` | Card, table and divider borders |
| `--color-input-border` | `#7b8ca3` | Input, select and textarea borders (3.4:1 on white) |
| `--color-primary` | `#533afd` | The one filled button per view, links, focus ring (6.2:1 on white) |
| `--color-primary-hover` | `#4434d4` | Primary hover |
| `--color-primary-press` | `#2e2b8c` | Primary pressed |
| `--color-primary-soft` | `#b9b9f9` | "Sync" in the logo on navy, subtle accents on navy |
| `--color-on-dark` | `#ffffff` | Text on navy and on the primary colour |
| `--color-on-dark-muted` | `rgba(255,255,255,0.75)` | Inactive nav links and footer text on navy |

Status tones (tint background + dark text from the same family; each pair is at least 4.5:1):

| Tone | Background | Text | Border (for messages) |
|---|---|---|---|
| success | `#d7f5e3` | `#0b5d33` | `#10b981` |
| warning | `#fcefd6` | `#7a4d0b` | `#f59e0b` |
| danger | `#fde2ea` | `#9b1747` | `#ef4444` |
| info | `#ebe9ff` | `#3a2bb8` | `#533afd` |
| neutral | `#eef2f6` | `#3c4f66` | `#a8b5c4` |

A solid danger button is `#c0183d` with white text (6.1:1).

Stripe itself has no semantic colour palette; these tones are this design's own addition, picked to sit with the indigo and navy.

### Type
- Inter throughout (Stripe's own font isn't free; its design notes name Inter as the closest open substitute).
- Page title: 32 px, weight 300, letter-spacing −0.64 px, line-height 1.1.
- Section title: 22 px, weight 300, letter-spacing −0.22 px.
- Card title: 18 px, weight 400.
- Body: 15 px, weight **400**, line-height 1.5. Stripe uses 300 for body text, but thin small text reads poorly on Windows screens, so body stays at 400.
- Caption and helper text: 13 px, weight 400.
- Table header labels: 12 px, weight 500, muted colour, normal case (no uppercase). Body cells use 14 px.
- Numbers and money in tables and stat cards use `font-variant-numeric: tabular-nums`.
- Buttons: 14 px, weight 500.

### Spacing, corners, depth
- Spacing scale: 4, 8, 12, 16, 24, 32, 64 px (`--space-1` … `--space-7`).
- Corners: tags and badges are pills (9999 px); inputs and buttons 6 px (as in the preview the owner picked); cards 12 px; dialogs 16 px.
- Depth: cards get `0 1px 3px rgba(0,55,112,0.08)`; dialogs and dropdowns get `0 8px 24px rgba(0,55,112,0.08), 0 2px 6px rgba(0,55,112,0.04)`. No `backdrop-filter` anywhere.
- Focus: every interactive element gets a visible `:focus-visible` ring, a 2 px primary outline offset by 2 px.

### App shell
- Body background becomes `--color-canvas-soft`, replacing today's navy gradient.
- Header: 64 px, `--color-navy`. It holds the logo and "Scholar" in white with "Sync" in `--color-primary-soft`, then the nav links: active in white on a `rgba(255,255,255,0.12)` pill, others in `--color-on-dark-muted`. The admin link and the user area come last.
- Main content: centred, max width 1200 px, padding 32 px 24 px (16 px sides on phones).
- Footer: `--color-navy`, same content as today, restyled only.

## 6. Shared pieces (global classes in `styles.css`)

| Class | What it is |
|---|---|
| `.ui-page` | Content container (max width, padding) |
| `.ui-page-header`, `.ui-page-title`, `.ui-page-subtitle` | Title and subtitle on the left, actions on the right; they stack below 640 px |
| `.ui-section`, `.ui-section-title` | A titled block inside a page |
| `.ui-card` | White, hairline border, 12 px corners, 24 px padding, card shadow |
| `.ui-table-wrap`, `.ui-table` | The table sits inside a wrapper that scrolls sideways on narrow screens. Header row in canvas-soft with muted 12 px labels, hairline row dividers, canvas-soft row hover. `.ui-num` cells are right-aligned with tabular numbers |
| `.ui-empty` | Muted, centred "nothing here yet" text, for use in a table cell or card |
| `.ui-btn` plus `.ui-btn-primary` / `-secondary` / `-danger` / `-ghost` / `-sm` | Buttons at least 36 px tall. Primary is filled indigo; secondary is white with an indigo border and indigo text; ghost is text only; danger is solid `#c0183d` |
| `.ui-icon-btn` | A square icon-only button. It needs an `aria-label` |
| `.ui-badge` plus `.ui-badge-success` / `-warning` / `-danger` / `-info` / `-neutral` | A pill status badge in the tone colours. It always keeps its text label, so status is never shown by colour alone |
| `.ui-field`, `.ui-label`, `.ui-input`, `.ui-help`, `.ui-field-error` | Label above the input. `.ui-input` styles input, select and textarea: 6 px corners, input-border colour, primary focus ring |
| `.ui-stat` (with `.ui-stat-label`, `.ui-stat-value`) | A stat card: muted label, 32 px weight-300 tabular value |
| `.ui-backdrop`, `.ui-dialog` | The look of the existing dialogs. Their behaviour (role, Escape, backdrop click) stays as it is |
| `.form-error`, `.form-success` | Kept with the same names and roles, restyled with the danger and success tones |

**Status to tone.** A new `statusTone(value)` in `frontend/src/app/shared/status.ts` returns `'success' | 'warning' | 'danger' | 'info' | 'neutral'`, reusing the existing `normalise`. It is unit-tested first. Starting mapping:

| Tone | Values |
|---|---|
| success | accepted, reviewed, paid, sent, confirmed, active, completed |
| warning | under_review, pending, queued, unpaid |
| danger | rejected, conflict, failed, cancelled |
| info | submitted |
| neutral | anything else |

The builder checks the real values against the database enums (`01-cms_create.sql`, `model/Status.java`, registration and payment statuses) and adjusts the mapping. The values actually stored are what count.

## 7. Rules every converted page must meet

1. No raw colours in the page's CSS (no hex, `rgb()`/`rgba()`/`hsl()`, or named colours such as `white`). Only `var(--…)` tokens. `transparent`, `currentColor` and `inherit` are fine. Shadows use the shadow tokens defined in piece 1.
2. Page title, cards, tables, buttons, badges, fields, messages and stat cards use the shared pieces. The page's CSS keeps only layout unique to the page.
3. Dead CSS is deleted: selectors that match nothing in the template, and Tailwind-style class names that do nothing (`text-red-500`, `mb-8`, `py-3 px-4`, `bg-gray-800`, …).
4. Light content on the canvas-soft background. No page-level dark backgrounds, except the home page hero.
5. At most one primary button per view.
6. Statuses are shown as `.ui-badge` with `statusTone`, and keep their text.
7. At 375 px wide there is no sideways page scroll. Tables scroll inside their wrapper; page headers, action rows and form grids stack.
8. Keyboard: a visible focus ring everywhere, and existing `role`, `tabindex` and keyboard handlers kept.
9. Contrast: text at least 4.5:1; large text, icons and control borders at least 3:1.
10. No `backdrop-filter`.
11. Button texts, input names and ids, and the classes listed in section 3 are unchanged (or their tests are updated in the same branch).
12. Icons come from the Material Icons font already loaded. No emoji used as icons.

**Enforcement.** Piece 1 adds an automated check: a spec that reads each converted page's CSS file and fails if it contains a raw colour. The list of converted files grows with each piece. It can read the files with `node:fs` (the Vitest runner runs in Node) or import them with Vite's `?raw` suffix; the builder picks whichever the Angular unit-test builder accepts. Styles written inline in a component's `styles:` array (the footer has no CSS file) count as that page's CSS and are checked too, or moved into a CSS file. This is each piece's failing test first: add the page to the list, watch the check fail, then convert the page.

## 8. Pieces, in order

Piece 1 comes first because every other piece depends on it. Pieces 2–6 touch separate files and can be done in any order, or in parallel sessions, after piece 1 is merged. Piece 7 comes last.

| # | Piece | Files | Done when |
|---|---|---|---|
| 1 | Shared styles, app shell, header, footer | `styles.css`, `shared/status.ts` (+spec), `layout/header/*`, `layout/footer/footer.component.ts` (its styles are inline), `app.css` | Tokens and `ui-` classes exist. `statusTone` is tested. The raw-colour check exists and covers the header, footer and `app.css`. The body background is canvas-soft, and the header and footer are restyled. **The header has a phone menu**: below 900 px a menu button (`aria-expanded`, `aria-controls`) opens the same links as a vertical list. It closes on link click and on Escape, and is tested first. This replaces today's rule that turns every nav link into a bare "•". The admin dashboard, which depends on the dark body background, keeps its dark look through its own CSS until piece 5 |
| 2 | Author pages | `paper-submission/*` (Material table and stepper), `registration-payment/*` | Section 7 rules met; both pages added to the colour check |
| 3 | Reviewer pages | `review-execution/*` (shell, dashboard, grading, discussion) | Section 7 rules met. The dashboard is no longer a white box floating over the footer. The Review button is readable |
| 4 | Chair pages | `conference/*` (list, details dialog, form), `tracks/*` (list, form), `review-setup/*`, `scheduling-program/*` (schedule, sessions, rooms) | Section 7 rules met |
| 5 | Admin dashboard | `admin-dashboard/*` | Light page; stat cards use `.ui-stat` (keeping `.stat-card`, `.stat-value`, `.stat-label`). Panels use the shared table, empty and error pieces. The template's stray `<html>`/`<head>`/`<body>` and the unpinned `unpkg.com/lucide@latest` script are removed; icons use Material Icons |
| 6 | Public pages and profile | `landing/*`, `auth/*`, `reviewer-registration/*`, `user-profile/*` | Section 7 rules met. The home page hero is a navy band with no blur; the floating cards are solid white; emoji are replaced with Material Icons; "How it works" moves to a light section. Lighthouse on home, login and conferences shows accessibility 100 (desktop and mobile); `docs/accessibility.md` is updated, with the blur item marked resolved and the new performance numbers |
| 7 | Clean-up and screenshots | `styles.css`, `index.html`, `README.md`, `docs/screenshots/` | Old global variables nothing uses any more are removed (`--accent-purple`, `--accent-pink`, …). The Inter font request is trimmed to the weights still used. README screenshots are retaken on seed data and the README image paths updated |

## 9. How each piece is checked

- Backend (`mvn test`, only if something in the backend changed) and frontend (`npx ng test --watch=false`) suites, `npm run lint` and `npx ng build` pass.
- The raw-colour check includes every page converted so far.
- The converted pages are viewed in a browser at 1280 px and 375 px wide with the seed data, logged in as the right role, and compared against the Style A preview. How to serve the frontend against a backend without disturbing the other session's Docker stack is left to the plan. The previous session briefly stopped that stack's frontend container so a local `ng serve` could use port 4200, because of the CORS rule.
- `docs/test-report.md` counts and rows are updated in the same commit.

## 10. Calls made here (check these while reading)

- Light working pages with navy header, footer and home hero only (the preview showed the navy bar; making the content light was part of the recommendation the owner accepted).
- Buttons have 6 px corners rather than Stripe's pills, matching the preview the owner chose.
- Body text is weight 400, not Stripe's 300, for legibility.
- The status tone colours and the input border colour are this design's own, chosen for contrast.
- No Material theme file: the Material pages are restyled through their existing override CSS.
- Shared pieces are global CSS classes with a `ui-` prefix, not new Angular components. Only `statusTone` is code.
- The header phone menu is added in piece 1. It's a behaviour change, but today's phone navigation is unusable.
- Main may look mixed between piece merges. Only the admin dashboard is known to need its temporary dark background.

## 11. Left to the builder

- Exact markup changes per page, and which page classes map to which shared pieces.
- The final status-to-tone mapping, once checked against the stored values.
- How to serve the app for browser checks (see section 9).
- Whether a page's existing media queries can simply go once the shared pieces stack on their own.

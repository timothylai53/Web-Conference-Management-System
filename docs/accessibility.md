# Accessibility and Lighthouse check

Last checked on 2027-01-02, after the Style A redesign, with Lighthouse 12.8.2 (headless Microsoft Edge) against the production build (`ng build`), on the three pages that need no login. The build was served on `http://localhost:4200` by a plain static server without compression (as in the first check on 2026-12-31), with the backend running on the seed data. Full reports for the mobile run: [home](lighthouse/home-mobile.html), [login](lighthouse/auth-mobile.html), [conferences](lighthouse/conference-mobile.html). Download them and open them in a browser.

## Scores

Mobile preset (simulated slow phone and network). First check (2026-12-31, after its fixes) → after the redesign (2027-01-02, after the fixes below):

| Page | Performance | Accessibility | Best practices | SEO |
|------|-------------|---------------|----------------|-----|
| Home `/` | 50 → **71** | 100 → 100 | 100 → 100 | 100 → 100 |
| Login `/auth` | 53 → **65** | 100 → 100 | 100 → 100 | 100 → 100 |
| Conferences `/conference` | 50 → **69** | 100 → 100 | 79 → **100** * | 100 → 100 |

Desktop preset, same two checks:

| Page | Performance | Accessibility | Best practices | SEO |
|------|-------------|---------------|----------------|-----|
| Home `/` | 58 → **97** | 100 → 100 | 100 → 100 | 100 → 100 |
| Login `/auth` | 91 → **97** | 100 → 100 | 100 → 100 | 100 → 100 |
| Conferences `/conference` | 81 → **97** | 100 → 100 | 78 → **100** * | 100 → 100 |

Scores move by a few points between runs of the same build.

\* In the first check the production build called the API at `http://host.docker.internal:8080`, which was not running, and that one failed request was the only best-practice finding. The build now calls port 8080 on the host the page was opened from, and the backend was running, so the finding is gone.

## What the re-run after the redesign found (2027-01-02)

Before these fixes the redesigned pages scored 92–96 for accessibility, and the footer jumped while pages loaded:

| Finding | Fix |
|---------|-----|
| Muted text (`--color-muted`, `#64748d`) was 4.49:1 on the soft grey page background, just under 4.5:1 (page subtitles, table header labels, the home page's step text) | Darkened to `#5f6f88` (4.8:1). `no-raw-colours.spec.ts` now checks that the ink and muted text colours reach 4.5:1 on both page backgrounds |
| The "Visit Website" link in the conference table was 19.5 px tall (WCAG 2.2 asks for 24 px tap targets) | It is at least 24 px tall |
| The footer was drawn at the top while the page's code loaded, then pushed down (layout shift 0.62 on login on mobile, 0.39 on home on desktop) | The footer appears once the first page is on screen (`app.ts`), and the footer logo has its `width` and `height`. Layout shift is now 0 on five of the six runs, and 0.047 on the conferences page on mobile (the web font swapping in) |

The redesign also fixed the first check's open item, the home page's blocking time: the frosted-glass blur (`backdrop-filter`) is gone from every page, and blocking time on mobile went from 1,950 ms to 160 ms.

## What the first check fixed (2026-12-31)

| Finding | Fix |
|---------|-----|
| 74 form labels not linked to their inputs (screen readers read the input without its name; clicking the label did nothing) | Every label now has `for` matching the input's `id`; repeated author and score fields use indexed ids. Labels that only captioned read-only text became `<span>` |
| 9 clickable `div`/`span`/`a` elements unreachable by keyboard | They have `role`, `tabindex="0"` and Enter (and Space where it acts as a button) handlers. Dialogs have `role="dialog"`, close on Escape, and close on a backdrop click without the old `stopPropagation` trick |
| Footer text contrast 3.8:1 (needs 4.5:1) | Lightened to `#94a3b8` (about 7:1 on the dark footer) |
| Headings skip levels (`h1` → `h3`/`h4`) | Footer column titles and the "No conferences found" heading are `h2`, styled as before |
| `logo.png` was 786 KB, 65% of the page weight, shown at 40 px | Resized to 160 px wide (27 KB); the home page dropped from 1,218 KB to 477 KB |
| No meta description; no `robots.txt` (the SPA served `index.html` instead) | Added both |

ESLint's accessibility rules (`templateAccessibility` in `frontend/eslint.config.js`) are now errors, so CI fails if a new page brings back an unlabelled input or a mouse-only control. `conference.spec.ts` checks that the details dialog opens from the keyboard and closes on Escape and on the backdrop.

## Still open

- **Mobile load time.** On the simulated slow phone the first text appears after about 4.2–4.6 s. The biggest saving Lighthouse lists is text compression (about 269 KB, 1.6 s): the test server sent files uncompressed, and the Docker image's nginx runs with its default configuration, which has gzip off too. `frontend/nginx.conf` now turns gzip on for the Docker image (added on 2027-01-02, after these measurements); the scores here haven't been re-measured with it. The next saving is about 142 KB of JavaScript that the first page doesn't use.
- **Logged-in pages** (paper submission, reviewing, registration) were checked only by the lint rules, not by Lighthouse, because Lighthouse runs without a login.
- **Colour contrast inside the app pages** wasn't measured by Lighthouse, for the same reason. They use the same colour tokens, and the contrast test covers the text colours on both page backgrounds; other pairs (badges, buttons) were not measured.

## Re-running it

```bash
cd frontend && npx ng build
# Start the backend on port 8080, then serve dist/frontend/browser on http://localhost:4200 (an origin the
# backend accepts) with any static server that falls back to index.html, then:
npx lighthouse@12.8.2 http://localhost:4200/auth --view
npx lighthouse@12.8.2 http://localhost:4200/auth --preset=desktop --view
```

On a PC without Chrome, first set `CHROME_PATH` to Microsoft Edge (`msedge.exe`).

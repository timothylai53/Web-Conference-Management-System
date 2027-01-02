# Accessibility and Lighthouse check

Checked on 2026-12-31 with Lighthouse 12.8.2 (headless Microsoft Edge) against the production build (`ng build`), on the three pages that need no login. Full reports for the mobile run: [home](lighthouse/home-mobile.html), [login](lighthouse/auth-mobile.html), [conferences](lighthouse/conference-mobile.html). Download them and open them in a browser.

## Scores

Mobile preset (simulated slow phone and network), before and after the fixes below:

| Page | Performance | Accessibility | Best practices | SEO |
|------|-------------|---------------|----------------|-----|
| Home `/` | 48 → 50 | 93 → **100** | 100 → 100 | 83 → **100** |
| Login `/auth` | 48 → 53 | 93 → **100** | 100 → 100 | 83 → **100** |
| Conferences `/conference` | 43 → 50 | 94 → **100** | 79 → 79 * | 83 → **100** |

Desktop preset, after the fixes:

| Page | Performance | Accessibility | Best practices | SEO |
|------|-------------|---------------|----------------|-----|
| Home `/` | 58 | 100 | 100 | 100 |
| Login `/auth` | 91 | 100 | 100 | 100 |
| Conferences `/conference` | 81 | 100 | 78 * | 100 |

\* The production build calls the API at `http://host.docker.internal:8080`, which was not running for this check. That one failed plain-HTTP request and its console error are the only best-practice findings; behind HTTPS with the API up they go away.

## What was fixed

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

- **Home page blocking time.** The routes are already lazy-loaded (`loadComponent` in `app.routes.ts`), and the first download is only about 105 KB. Most of the blocking time was one long rendering task, not script: a test build without the frosted-glass blur (`backdrop-filter`) on the landing page's floating cards cut it from 1.5–1.7 s to 0.3–1.1 s (two runs each, mobile preset; the scores moved from 51 to 54–55). **Resolved in the Style A redesign (2027-01-02):** the home page no longer uses `backdrop-filter` anywhere (the hero is a solid navy band and the floating cards are solid white). The scores above were not re-measured after the redesign, because Lighthouse isn't installed on this PC and `npx lighthouse` would have had to download it; re-run it with the steps below to get the new numbers. The floating animation stops for people who turn on "reduce motion".
- **Logged-in pages** (paper submission, reviewing, registration) were checked only by the lint rules, not by Lighthouse, because Lighthouse runs without a login.
- **Colour contrast inside the app pages** was not measured, for the same reason.

## Re-running it

```bash
cd frontend && npx ng build
# serve dist/frontend/browser with any static server that falls back to index.html, then:
npx lighthouse http://localhost:4300/auth --view
```

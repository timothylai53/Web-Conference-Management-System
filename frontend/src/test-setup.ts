// The app runs with zone.js (main.ts, app.config.ts), so the unit tests do too: a page then
// re-renders after an HTTP response or timer exactly as it does in the browser.
// Loaded here rather than as a build polyfill, which splits the test bundle in a way that
// breaks shared modules between spec files.
import 'zone.js';
import 'zone.js/testing';

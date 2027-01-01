import { provideZoneChangeDetection } from '@angular/core';

// Same change detection as app.config.ts (zone.js is loaded by test-setup.ts)
export default [provideZoneChangeDetection({ eventCoalescing: true })];

import { apiUrlFor } from './api-url';

// Production build (Docker image / Jenkins). The API is on port 8080 of the host the page was
// opened from, so http://localhost:4200 calls localhost:8080 and Jenkins'
// http://host.docker.internal:4200 calls host.docker.internal:8080. Change it here if you deploy
// the backend somewhere else.
export const environment = {
  apiUrl: apiUrlFor(window.location)
};

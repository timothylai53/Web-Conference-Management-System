/**
 * The backend runs next to the frontend on port 8080, so the API is on whichever host the page
 * was opened from: localhost on your own PC, host.docker.internal in Jenkins.
 */
export function apiUrlFor(page: Pick<Location, 'protocol' | 'hostname'>): string {
  return `${page.protocol}//${page.hostname}:8080/api`;
}

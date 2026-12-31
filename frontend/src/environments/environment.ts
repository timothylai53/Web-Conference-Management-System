// Production build (Docker image / Jenkins). The browser reaches the backend through
// host.docker.internal in that setup; change it here if you deploy somewhere else.
export const environment = {
  apiUrl: 'http://host.docker.internal:8080/api'
};

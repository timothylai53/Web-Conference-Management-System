import { apiUrlFor } from './api-url';

describe('apiUrlFor', () => {
  it('calls the backend on the host the page was opened from', () => {
    expect(apiUrlFor({ protocol: 'http:', hostname: 'localhost' })).toBe('http://localhost:8080/api');
    expect(apiUrlFor({ protocol: 'http:', hostname: '127.0.0.1' })).toBe('http://127.0.0.1:8080/api');
    expect(apiUrlFor({ protocol: 'http:', hostname: '192.168.1.20' })).toBe('http://192.168.1.20:8080/api');
  });

  it('keeps the Jenkins setup working', () => {
    expect(apiUrlFor({ protocol: 'http:', hostname: 'host.docker.internal' })).toBe('http://host.docker.internal:8080/api');
  });
});

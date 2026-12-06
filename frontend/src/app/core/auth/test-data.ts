import { AuthResponse, User } from './auth.models';

/** Shared fixtures for unit tests. */
export const TEST_USER: User = {
  id: 7,
  email: 'eve@example.com',
  firstName: 'Eve',
  lastName: 'Martin',
  role: 'EMPLOYEE',
  enabled: true,
  createdAt: '2026-12-01T10:00:00Z',
};

export function authResponse(user: User = TEST_USER, expiresIn = 3600): AuthResponse {
  return { accessToken: 'token-123', tokenType: 'Bearer', expiresIn, user };
}

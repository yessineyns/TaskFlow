export type Role = 'ADMIN' | 'MANAGER' | 'EMPLOYEE';

/** Mirrors the backend's UserResponse. */
export interface User {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  role: Role;
  enabled: boolean;
  createdAt: string;
}

/** Mirrors the backend's AuthResponse. */
export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
}

import { Role } from '../../core/auth/auth.models';

/** Mirrors the backend's UserSummary. */
export interface UserSummary {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
}

export interface Project {
  id: number;
  name: string;
  description: string | null;
  owner: UserSummary;
  memberCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface ProjectRequest {
  name: string;
  description: string | null;
}

export interface Member {
  userId: number;
  email: string;
  firstName: string;
  lastName: string;
  role: Role;
  owner: boolean;
  joinedAt: string;
}

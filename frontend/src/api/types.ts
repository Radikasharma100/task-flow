export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH';

export interface User {
  id: number;
  name: string;
  email: string;
  createdAt: string;
}

export interface UserSummary {
  id: number;
  name: string;
  email: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresAt: string;
  user: User;
}

export interface Project {
  id: number;
  name: string;
  description: string | null;
  owner: UserSummary;
  createdAt: string;
}

export interface ProjectInput {
  name: string;
  description?: string;
}

export interface Task {
  id: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  dueDate: string | null;
  overdue: boolean;
  assignee: UserSummary | null;
  projectId: number;
  createdAt: string;
  updatedAt: string;
}

/** Fields edited through the task form. */
export interface TaskInput {
  title: string;
  description: string | null;
  priority: TaskPriority;
  dueDate: string | null;
  assigneeEmail: string | null;
}

export interface TaskUpdateInput extends TaskInput {
  status: TaskStatus;
}

export interface ProjectSummary {
  projectId: number;
  total: number;
  byStatus: Record<TaskStatus, number>;
  overdue: number;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface TaskQuery {
  status?: TaskStatus;
  priority?: TaskPriority;
  assigneeId?: number;
  sort?: 'dueDate' | 'priority';
  direction?: 'asc' | 'desc';
  page?: number;
  size?: number;
}

export interface FieldError {
  field: string;
  message: string;
}

/** The error body every failing backend endpoint returns. */
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors: FieldError[];
}

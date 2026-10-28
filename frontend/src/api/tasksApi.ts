import { http } from './client';
import type { Page, Task, TaskInput, TaskQuery, TaskStatus, TaskUpdateInput } from './types';

export const tasksApi = {
  list: (projectId: number, query: TaskQuery = {}) =>
    http.get<Page<Task>>(`/projects/${projectId}/tasks`, { params: query }).then((r) => r.data),

  create: (projectId: number, input: TaskInput) =>
    http.post<Task>(`/projects/${projectId}/tasks`, input).then((r) => r.data),

  update: (taskId: number, input: TaskUpdateInput) =>
    http.put<Task>(`/tasks/${taskId}`, input).then((r) => r.data),

  updateStatus: (taskId: number, status: TaskStatus) =>
    http.patch<Task>(`/tasks/${taskId}/status`, { status }).then((r) => r.data),

  remove: (taskId: number) => http.delete<void>(`/tasks/${taskId}`).then(() => undefined),
};

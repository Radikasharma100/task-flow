import { http } from './client';
import type { Project, ProjectInput, ProjectSummary } from './types';

export const projectsApi = {
  list: () => http.get<Project[]>('/projects').then((r) => r.data),

  create: (input: ProjectInput) => http.post<Project>('/projects', input).then((r) => r.data),

  summary: (projectId: number) =>
    http.get<ProjectSummary>(`/projects/${projectId}/summary`).then((r) => r.data),
};

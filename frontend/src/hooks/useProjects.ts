import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { projectsApi } from '../api/projectsApi';
import type { ProjectInput } from '../api/types';

export const projectKeys = {
  all: ['projects'] as const,
  summary: (projectId: number) => ['projects', projectId, 'summary'] as const,
};

export function useProjects() {
  return useQuery({ queryKey: projectKeys.all, queryFn: projectsApi.list });
}

export function useCreateProject() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: ProjectInput) => projectsApi.create(input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: projectKeys.all }),
  });
}

export function useProjectSummary(projectId: number) {
  return useQuery({ queryKey: projectKeys.summary(projectId), queryFn: () => projectsApi.summary(projectId) });
}

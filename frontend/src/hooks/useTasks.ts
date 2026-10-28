import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { tasksApi } from '../api/tasksApi';
import type { TaskInput, TaskQuery, TaskStatus, TaskUpdateInput } from '../api/types';
import { projectKeys } from './useProjects';

export const taskKeys = {
  project: (projectId: number) => ['projects', projectId, 'tasks'] as const,
  list: (projectId: number, query: TaskQuery) => ['projects', projectId, 'tasks', query] as const,
};

export function useTasks(projectId: number, query: TaskQuery) {
  return useQuery({
    queryKey: taskKeys.list(projectId, query),
    queryFn: () => tasksApi.list(projectId, query),
    placeholderData: (previous) => previous,
  });
}

/** After any task change, refresh the task lists and the summary of that project. */
function useInvalidateProject(projectId: number) {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: taskKeys.project(projectId) }),
      queryClient.invalidateQueries({ queryKey: projectKeys.summary(projectId) }),
    ]);
}

export function useCreateTask(projectId: number) {
  const invalidate = useInvalidateProject(projectId);
  return useMutation({
    mutationFn: (input: TaskInput) => tasksApi.create(projectId, input),
    onSuccess: invalidate,
  });
}

export function useUpdateTask(projectId: number) {
  const invalidate = useInvalidateProject(projectId);
  return useMutation({
    mutationFn: ({ taskId, input }: { taskId: number; input: TaskUpdateInput }) => tasksApi.update(taskId, input),
    onSuccess: invalidate,
  });
}

export function useUpdateTaskStatus(projectId: number) {
  const invalidate = useInvalidateProject(projectId);
  return useMutation({
    mutationFn: ({ taskId, status }: { taskId: number; status: TaskStatus }) => tasksApi.updateStatus(taskId, status),
    onSuccess: invalidate,
  });
}

export function useDeleteTask(projectId: number) {
  const invalidate = useInvalidateProject(projectId);
  return useMutation({
    mutationFn: (taskId: number) => tasksApi.remove(taskId),
    onSuccess: invalidate,
  });
}

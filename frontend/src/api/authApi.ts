import { http } from './client';
import type { AuthResponse, User } from './types';

export const authApi = {
  register: (input: { name: string; email: string; password: string }) =>
    http.post<User>('/auth/register', input).then((r) => r.data),

  login: (input: { email: string; password: string }) =>
    http.post<AuthResponse>('/auth/login', input).then((r) => r.data),
};

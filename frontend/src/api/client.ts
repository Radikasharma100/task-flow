import axios from 'axios';
import { toApiError } from './errors';
import { tokenStorage } from '../auth/tokenStorage';

/** Single axios instance used by every API module. Requests go to relative /api URLs. */
export const http = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' },
});

type UnauthorizedHandler = (message: string) => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

/** Lets the auth layer react (log out + redirect) when the backend rejects the token. */
export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

http.interceptors.request.use((config) => {
  const token = tokenStorage.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const apiError = toApiError(error);
    const isAuthCall = String(error?.config?.url ?? '').startsWith('/auth/');
    if (apiError.status === 401 && !isAuthCall && unauthorizedHandler) {
      unauthorizedHandler(
        apiError.message === 'Token has expired'
          ? 'Your session has expired. Please log in again.'
          : 'Please log in to continue.',
      );
    }
    return Promise.reject(apiError);
  },
);

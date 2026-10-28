import axios from 'axios';
import type { ApiErrorBody } from './types';

/** Normalised error thrown by the API layer so components never deal with axios internals. */
export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(message: string, status: number, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error;
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as Partial<ApiErrorBody> | undefined;
    const status = error.response?.status ?? 0;
    if (!error.response) {
      return new ApiError('Unable to reach the server. Please check your connection and try again.', 0);
    }
    const fieldErrors: Record<string, string> = {};
    (body?.fieldErrors ?? []).forEach((fe) => {
      if (!fieldErrors[fe.field]) fieldErrors[fe.field] = fe.message;
    });
    return new ApiError(body?.message || error.message || 'Request failed', status, fieldErrors);
  }
  return new ApiError(error instanceof Error ? error.message : 'Something went wrong', 0);
}

export function errorMessage(error: unknown): string {
  return toApiError(error).message;
}

const TOKEN_KEY = 'taskflow.token';
const USER_KEY = 'taskflow.user';

function safe<T>(fn: () => T, fallback: T): T {
  try {
    return fn();
  } catch {
    return fallback;
  }
}

/** Persists the JWT (and the logged-in user) in localStorage. */
export const tokenStorage = {
  get: (): string | null => safe(() => localStorage.getItem(TOKEN_KEY), null),
  set: (token: string) => safe(() => localStorage.setItem(TOKEN_KEY, token), undefined),
  clear: () =>
    safe(() => {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    }, undefined),
  getUser: <T>(): T | null =>
    safe(() => {
      const raw = localStorage.getItem(USER_KEY);
      return raw ? (JSON.parse(raw) as T) : null;
    }, null),
  setUser: (user: unknown) => safe(() => localStorage.setItem(USER_KEY, JSON.stringify(user)), undefined),
};

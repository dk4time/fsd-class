import axios from 'axios';

/**
 * One Axios instance for the whole app.
 *  - withCredentials: send the HttpOnly access_token cookie (the token is never touched by JavaScript)
 *  - success: unwrap the common envelope, so callers get { success, message, data, ... } directly
 *  - error:   turn every failure into an ApiError with the server's message, code and field errors
 */
export class ApiError extends Error {
  constructor(message, code, status, errors) {
    super(message);
    this.code = code;
    this.status = status;
    this.errors = errors || [];
  }

  /** { title: "Title must be 5 to 120 characters", ... } for showing next to form fields */
  fieldErrors() {
    return Object.fromEntries(this.errors.map((e) => [e.field, e.message]));
  }
}

const api = axios.create({ baseURL: '/api', withCredentials: true });

let onSessionExpired = () => {};
export function setSessionExpiredHandler(handler) {
  onSessionExpired = handler;
}

api.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const body = error.response?.data;
    const status = error.response?.status ?? 0;
    const apiError = body?.success === false
      ? new ApiError(body.message, body.code, status, body.errors)
      : new ApiError(status === 0 ? 'Cannot reach the server. Is the backend running?' : 'Unexpected error', 'NETWORK', status, []);

    const isAuthCall = error.config?.url?.startsWith('/auth/');
    if (status === 401 && !isAuthCall) {
      onSessionExpired(apiError.message); // token expired, logged out elsewhere, account deactivated...
    }
    return Promise.reject(apiError);
  },
);

export default api;

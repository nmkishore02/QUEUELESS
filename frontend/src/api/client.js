import axios from 'axios';

export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8090';

const TOKEN_KEY = 'queueless.token';

/** The login token lives in localStorage so a page refresh keeps the user logged in. */
export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

const client = axios.create({ baseURL: `${API_URL}/api`, timeout: 10000 });

// Request interceptor: attach the token to every call, in one place.
client.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let unauthorizedHandler = null;

/** AuthContext registers what to do when the server says the session is no longer valid. */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

// Response interceptor: a 401 on anything except the login call itself means
// the token expired or is invalid, so log the user out.
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginCall = error.config?.url?.startsWith('/auth/login');
    if (error.response?.status === 401 && !isLoginCall && unauthorizedHandler) {
      unauthorizedHandler();
    }
    return Promise.reject(error);
  },
);

/** A message fit to show the user, taken from the backend's ApiError when there is one. */
export function errorMessage(error) {
  if (error.response?.data?.message) {
    return error.response.data.message;
  }
  if (error.code === 'ECONNABORTED') {
    return 'The server took too long to respond. Please try again.';
  }
  if (!error.response) {
    return 'Cannot reach the server. Check that the backend is running.';
  }
  return 'Something went wrong. Please try again.';
}

/** Per-field validation messages from a 400 response: { email: '...', password: '...' }. */
export function fieldErrors(error) {
  return error.response?.data?.fieldErrors ?? {};
}

export default client;

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:3000";

export const getAuthToken = () =>
  localStorage.getItem("token") ||
  localStorage.getItem("jwt") ||
  localStorage.getItem("accessToken") ||
  "";

export const getTokenPayload = () => {
  try {
    const token = getAuthToken();
    const part = token.split(".")[1];
    return part ? JSON.parse(atob(part)) : {};
  } catch {
    return {};
  }
};

export const authHeaders = (extra = {}) => {
  const token = getAuthToken();
  return {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...extra,
  };
};

export async function apiRequest(path, options = {}) {
  const res = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: authHeaders(options.headers || {}),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || data.detail || `Request failed (${res.status})`);
  }
  return data;
}

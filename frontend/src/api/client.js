import axios from "axios";

export const STORAGE_KEY = "calmaspace_auth";

// Adresse du backend : configurable via VITE_API_URL (fichier frontend/.env.local),
// par exemple si le port 8081 est déjà utilisé sur la machine. Par défaut : port 8081.
const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8081/api",
});

apiClient.interceptors.request.use((config) => {
  const raw = localStorage.getItem(STORAGE_KEY);
  if (raw) {
    const { token } = JSON.parse(raw);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem(STORAGE_KEY);
      if (window.location.pathname !== "/login") {
        window.location.href = "/login";
      }
    }
    return Promise.reject(error);
  }
);

export default apiClient;

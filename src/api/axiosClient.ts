import axios from 'axios';

const axiosClient = axios.create({
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

axiosClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  const isPublicAuthRequest = [
    '/auth/login',
    '/auth/refresh',
    '/auth/logout',
  ].some((path) => config.url?.startsWith(path));

  if (token && config.headers && !isPublicAuthRequest) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export default axiosClient;

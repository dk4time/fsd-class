import api from './client.js';

/** Every backend call in one place. Each returns the envelope: use .data for the payload. */

export const auth = {
  me: () => api.get('/auth/me'),
  login: (email, password) => api.post('/auth/login', { email, password }),
  register: (body) => api.post('/auth/register', body),
  logout: () => api.post('/auth/logout'),
};

export const requests = {
  search: (params) => api.get('/requests', { params, paramsSerializer: { indexes: null } }),
  get: (id) => api.get(`/requests/${id}`),
  create: (body) => api.post('/requests', body),
  update: (id, body) => api.put(`/requests/${id}`, body),
  remove: (id) => api.delete(`/requests/${id}`),
  submit: (id) => api.post(`/requests/${id}/submit`),
  approve: (id, remarks) => api.post(`/requests/${id}/approve`, { remarks }),
  reject: (id, reason) => api.post(`/requests/${id}/reject`, { reason }),
  close: (id) => api.post(`/requests/${id}/close`),
  archive: (id) => api.post(`/requests/${id}/archive`),
  reassign: (id, reviewerId) => api.patch(`/requests/${id}/reviewer`, { reviewerId }),
};

export const dashboard = {
  stats: () => api.get('/dashboard/stats'),
};

export const admin = {
  users: (params) => api.get('/admin/users', { params }),
  changeRole: (id, role) => api.patch(`/admin/users/${id}/role`, { role }),
  changeStatus: (id, active) => api.patch(`/admin/users/${id}/status`, { active }),
  config: () => api.get('/admin/config'),
  saveConfig: (body) => api.put('/admin/config', body),
  runJobs: () => api.post('/admin/jobs/run'),
  audit: (params) => api.get('/admin/audit-logs', { params, paramsSerializer: { indexes: null } }),
};

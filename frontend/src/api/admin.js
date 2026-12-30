import client from './client.js';

/** params: { serviceId, status: ['WAITING', ...], date } - all optional. */
export function listTokens({ serviceId, statuses } = {}) {
  const params = new URLSearchParams();
  if (serviceId) {
    params.append('serviceId', serviceId);
  }
  // Repeated parameter: ?status=WAITING&status=CALLED
  (statuses ?? []).forEach((status) => params.append('status', status));
  return client.get('/admin/tokens', { params }).then((res) => res.data);
}

export const callNext = (serviceId) => client.post(`/admin/services/${serviceId}/call-next`).then((res) => res.data);
export const updateStatus = (tokenId, status, note) =>
  client.patch(`/admin/tokens/${tokenId}/status`, { status, note }).then((res) => res.data);
export const getStats = () => client.get('/admin/stats').then((res) => res.data);
export const listAllServices = () => client.get('/admin/services').then((res) => res.data);

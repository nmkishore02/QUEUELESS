import client from './client.js';

export const listServices = () => client.get('/services').then((res) => res.data);
export const myTokens = () => client.get('/tokens/my').then((res) => res.data);
export const generateToken = (serviceId) => client.post('/tokens', { serviceId }).then((res) => res.data);
export const cancelToken = (tokenId) => client.patch(`/tokens/${tokenId}/cancel`).then((res) => res.data);

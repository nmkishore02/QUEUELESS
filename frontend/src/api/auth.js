import client from './client.js';

export const register = (data) => client.post('/auth/register', data).then((res) => res.data);
export const login = (email, password) => client.post('/auth/login', { email, password }).then((res) => res.data);
export const me = () => client.get('/auth/me').then((res) => res.data);

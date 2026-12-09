import { http } from './http'

export const resolveFileUrl = (storageKey) => {
    if (!storageKey) return '';
    if (storageKey.startsWith('http://') || storageKey.startsWith('https://') || storageKey.startsWith('blob:')) {
        return storageKey;
    }
    const cleanKey = storageKey.startsWith('/') ? storageKey.slice(1) : storageKey;
    const baseURL = http.defaults.baseURL || '/api/v1';
    return `${baseURL}/files?storageKey=${encodeURIComponent(cleanKey)}`;
};
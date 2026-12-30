import { stringify } from 'query-string';

import { APP_CONFIG } from '../../conf';
import { get } from './http';

const baseURL = `${APP_CONFIG.apiUrl}/v2/profiles`;

export const profileAPI = {
  getTopRatedProfiles: (page, pageSize) => {
    const params = stringify({ page, pageSize });
    return get(`${baseURL}?${params}`);
  },

  getProfileByUsername: username => {
    return get(`${baseURL}/username/${username}`);
  },

  getProfile: userJid => {
    return get(`${baseURL}/${userJid}`);
  },
};

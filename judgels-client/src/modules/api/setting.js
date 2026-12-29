import { APP_CONFIG } from '../../conf';
import { get, post } from './http';

const baseURL = `${APP_CONFIG.apiUrl}/v2/settings`;

export const settingAPI = {
  getSettings: token => {
    return get(baseURL, token);
  },

  updateSettings: (token, data) => {
    return post(baseURL, token, data);
  },
};

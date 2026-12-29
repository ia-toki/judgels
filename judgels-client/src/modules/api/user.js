import { stringify } from 'query-string';

import { APP_CONFIG } from '../../conf';
import { get, postText } from './http';

export const baseUsersURL = `${APP_CONFIG.apiUrl}/v2/users`;

export function baseUserURL(userJid) {
  return `${baseUsersURL}/${userJid}`;
}

export const userAPI = {
  getUser: (token, userJid) => {
    return get(`${baseUsersURL}/${userJid}`, token);
  },

  getMyself: token => {
    return get(`${baseUsersURL}/me`, token);
  },

  getUsers: (token, term, page, orderBy, orderDir) => {
    const params = stringify({ term, page, orderBy, orderDir });
    return get(`${baseUsersURL}?${params}`, token);
  },

  getUserByUsername: (token, username) => {
    return get(`${baseUsersURL}/username/${username}`, token);
  },

  importUsers: (token, csv) => {
    return postText(`${baseUsersURL}/import`, token, csv);
  },
};

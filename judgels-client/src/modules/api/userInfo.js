import { get, post } from './http';
import { baseUserURL } from './user';

export const userInfoGender = {
  MALE: 'Male',
  FEMALE: 'Female',
};

// The server keeps the fields left out of an update, so forms fill in their cleared fields from this.
export const emptyUserInfo = {
  name: '',
  gender: '',
  country: '',
  homeAddress: '',
  shirtSize: '',
  institutionName: '',
  institutionCountry: '',
  institutionProvince: '',
  institutionCity: '',
};

const baseURL = userJid => `${baseUserURL(userJid)}/info`;

export const userInfoAPI = {
  getInfo: (token, userJid) => {
    return get(baseURL(userJid), token);
  },

  updateInfo: (token, userJid, userInfo) => {
    return post(baseURL(userJid), token, userInfo);
  },
};

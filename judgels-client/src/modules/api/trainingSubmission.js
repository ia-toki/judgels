import { stringify } from 'query-string';

import { APP_CONFIG } from '../../conf';
import { get, post, postMultipart } from './http';

export const baseSubmissionsURL = `${APP_CONFIG.apiUrl}/v4/training/submissions/programming`;

export const trainingSubmissionAPI = {
  getSubmission: (token, submissionJid) => {
    return get(`${baseSubmissionsURL}/${submissionJid}`, token);
  },

  getSubmissions: (token, containerJid, username, problemJid, problemAlias, beforeId, afterId) => {
    const params = stringify({ containerJid, username, problemJid, problemAlias, beforeId, afterId });
    return get(`${baseSubmissionsURL}?${params}`, token);
  },

  getSubmissionWithSourceById: (token, submissionId, language) => {
    const params = stringify({ language });
    return get(`${baseSubmissionsURL}/id/${submissionId}?${params}`, token);
  },

  createSubmission: (token, containerJid, problemAlias, gradingLanguage, sourceFiles) => {
    const parts = { containerJid, problemAlias, gradingLanguage, ...sourceFiles };
    return postMultipart(baseSubmissionsURL, token, parts);
  },

  regradeSubmission: (token, submissionJid) => {
    return post(`${baseSubmissionsURL}/${submissionJid}/regrade`, token);
  },

  regradeSubmissions: (token, containerJid, username, problemJid, problemAlias) => {
    const params = stringify({ containerJid, username, problemJid, problemAlias });
    return post(`${baseSubmissionsURL}/regrade?${params}`, token);
  },
};

import { stringify } from 'query-string';

import { baseContestsURL } from './contest';
import { download, get, post, postMultipart } from './http';

const baseURL = `${baseContestsURL}/submissions/programming`;

export const contestSubmissionAPI = {
  getSubmissions: (token, contestJid, username, problemAlias, page) => {
    const params = stringify({ contestJid, username, problemAlias, page });
    return get(`${baseURL}?${params}`, token);
  },

  getUserProblemSubmissions: (token, contestJid, username, problemAlias) => {
    const params = stringify({ contestJid, username, problemAlias });
    return get(`${baseURL}/user-problem?${params}`, token);
  },

  getSubmissionWithSourceById: (token, submissionId, language) => {
    const params = stringify({ language });
    return get(`${baseURL}/id/${submissionId}?${params}`, token);
  },

  createSubmission: (token, contestJid, problemAlias, gradingLanguage, sourceFiles) => {
    const parts = { contestJid, problemAlias, gradingLanguage, ...sourceFiles };
    return postMultipart(baseURL, token, parts);
  },

  regradeSubmission: (token, submissionJid) => {
    return post(`${baseURL}/${submissionJid}/regrade`, token);
  },

  regradeSubmissions: (token, contestJid, username, problemAlias) => {
    const params = stringify({ contestJid, username, problemAlias });
    return post(`${baseURL}/regrade?${params}`, token);
  },

  downloadSubmission: (token, submissionJid) => {
    return download(`${baseURL}/${submissionJid}/download`, token);
  },
};

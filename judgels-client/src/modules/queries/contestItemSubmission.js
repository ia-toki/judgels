import { queryOptions } from '@tanstack/react-query';

import { contestItemSubmissionAPI } from '../api/contestItemSubmission';
import { ForbiddenError, NotFoundError } from '../api/error';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const contestItemSubmissionsQueryOptions = (contestJid, params) => {
  const { username, problemAlias, page } = params || {};
  return queryOptions({
    queryKey: ['contest', contestJid, 'submissions', 'bundle', ...(params ? [params] : [])],
    meta: { persist: false },
    queryFn: () => contestItemSubmissionAPI.getItemSubmissions(getToken(), contestJid, username, problemAlias, page),
    throwOnError: error => error instanceof ForbiddenError || error instanceof NotFoundError,
  });
};

export const contestItemSubmissionSummaryQueryOptions = (contestJid, params) => {
  const { username, language } = params || {};
  return queryOptions({
    queryKey: ['contest', contestJid, 'submissions', 'bundle', 'summary', ...(params ? [params] : [])],
    meta: { persist: false },
    queryFn: () => contestItemSubmissionAPI.getItemSubmissionSummary(getToken(), contestJid, username, language),
    throwOnError: error => error instanceof ForbiddenError || error instanceof NotFoundError,
  });
};

export const contestLatestItemSubmissionsQueryOptions = (contestJid, problemAlias) => {
  return queryOptions({
    queryKey: ['contest', contestJid, 'submissions', 'bundle', 'answers', { problemAlias }],
    meta: { persist: false },
    queryFn: () => contestItemSubmissionAPI.getLatestItemSubmissions(getToken(), contestJid, problemAlias),
  });
};

export const createContestItemSubmissionMutationOptions = (contestJid, problemAlias) => ({
  mutationFn: async ({ itemJid, answer }) => {
    await contestItemSubmissionAPI.createItemSubmission(getToken(), {
      containerJid: contestJid,
      problemAlias,
      itemJid,
      answer,
    });
  },
  onSuccess: () => {
    queryClient.invalidateQueries(contestLatestItemSubmissionsQueryOptions(contestJid, problemAlias));
  },
});

export const regradeContestItemSubmissionsMutationOptions = contestJid => ({
  mutationFn: ({ username, problemAlias } = {}) =>
    contestItemSubmissionAPI.regradeItemSubmissions(getToken(), contestJid, username, problemAlias),
  onSuccess: () => {
    queryClient.invalidateQueries(contestItemSubmissionsQueryOptions(contestJid));
    queryClient.invalidateQueries(contestItemSubmissionSummaryQueryOptions(contestJid));
  },
});

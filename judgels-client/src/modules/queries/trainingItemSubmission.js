import { queryOptions } from '@tanstack/react-query';

import { ForbiddenError, NotFoundError } from '../api/error';
import { trainingItemSubmissionAPI } from '../api/trainingItemSubmission';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const chapterLatestItemSubmissionsQueryOptions = (chapterJid, problemAlias) =>
  queryOptions({
    queryKey: ['training', 'submissions', 'bundle', 'answers', { containerJid: chapterJid, problemAlias }],
    meta: { persist: false },
    queryFn: () => trainingItemSubmissionAPI.getLatestItemSubmissions(getToken(), chapterJid, problemAlias),
  });

export const chapterItemSubmissionSummaryQueryOptions = (chapterJid, params) => {
  const { problemAlias, language } = params || {};
  return queryOptions({
    queryKey: ['training', 'submissions', 'bundle', 'summary', { containerJid: chapterJid, ...params }],
    meta: { persist: false },
    queryFn: () =>
      trainingItemSubmissionAPI.getItemSubmissionSummary(getToken(), chapterJid, undefined, problemAlias, language),
  });
};

export const createChapterItemSubmissionMutationOptions = (chapterJid, problemAlias) => ({
  mutationFn: async ({ itemJid, answer }) => {
    await trainingItemSubmissionAPI.createItemSubmission(getToken(), {
      containerJid: chapterJid,
      problemAlias,
      itemJid,
      answer,
    });
  },
  onSuccess: () => {
    queryClient.invalidateQueries(chapterLatestItemSubmissionsQueryOptions(chapterJid, problemAlias));
  },
});

export const problemSetItemSubmissionsQueryOptions = (problemSetJid, params) => {
  const { username, problemAlias, page } = params || {};
  return queryOptions({
    queryKey: ['training', 'submissions', 'bundle', { containerJid: problemSetJid, ...params }],
    meta: { persist: false },
    queryFn: () =>
      trainingItemSubmissionAPI.getItemSubmissions(getToken(), problemSetJid, username, problemAlias, page),
  });
};

export const problemSetItemSubmissionSummaryQueryOptions = (problemSetJid, params) => {
  const { username, problemAlias, language } = params || {};
  return queryOptions({
    queryKey: ['training', 'submissions', 'bundle', 'summary', { containerJid: problemSetJid, ...params }],
    meta: { persist: false },
    queryFn: () =>
      trainingItemSubmissionAPI.getItemSubmissionSummary(getToken(), problemSetJid, username, problemAlias, language),
    throwOnError: error => error instanceof ForbiddenError || error instanceof NotFoundError,
  });
};

export const problemSetLatestItemSubmissionsQueryOptions = (problemSetJid, problemAlias) =>
  queryOptions({
    queryKey: ['training', 'submissions', 'bundle', 'answers', { containerJid: problemSetJid, problemAlias }],
    meta: { persist: false },
    queryFn: () => trainingItemSubmissionAPI.getLatestItemSubmissions(getToken(), problemSetJid, problemAlias),
  });

export const createProblemSetItemSubmissionMutationOptions = (problemSetJid, problemAlias) => ({
  mutationFn: async ({ itemJid, answer }) => {
    await trainingItemSubmissionAPI.createItemSubmission(getToken(), {
      containerJid: problemSetJid,
      problemAlias,
      itemJid,
      answer,
    });
  },
  onSuccess: () => {
    queryClient.invalidateQueries(problemSetLatestItemSubmissionsQueryOptions(problemSetJid, problemAlias));
  },
});

export const regradeProblemSetItemSubmissionMutationOptions = problemSetJid => ({
  mutationFn: submissionJid => trainingItemSubmissionAPI.regradeItemSubmission(getToken(), submissionJid),
  onSuccess: () => {
    queryClient.invalidateQueries(problemSetItemSubmissionsQueryOptions(problemSetJid));
    queryClient.invalidateQueries(problemSetItemSubmissionSummaryQueryOptions(problemSetJid));
  },
});

export const regradeProblemSetItemSubmissionsMutationOptions = problemSetJid => ({
  mutationFn: ({ username, problemAlias } = {}) =>
    trainingItemSubmissionAPI.regradeItemSubmissions(getToken(), problemSetJid, username, problemAlias),
  onSuccess: () => {
    queryClient.invalidateQueries(problemSetItemSubmissionsQueryOptions(problemSetJid));
    queryClient.invalidateQueries(problemSetItemSubmissionSummaryQueryOptions(problemSetJid));
  },
});

import { queryOptions } from '@tanstack/react-query';

import { NotFoundError, RemoteError } from '../api/error';
import { ProblemSetErrors, problemSetAPI } from '../api/problemSet';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';
import { isTrainingEnabled } from '../webConfig';

export const problemSetsQueryOptions = params => {
  const { archiveSlug, term, page } = params || {};
  return queryOptions({
    queryKey: ['problem-sets', ...(params ? [params] : [])],
    queryFn: () => problemSetAPI.getProblemSets(getToken(), archiveSlug, term, page),
    throwOnError: error => error instanceof NotFoundError,
  });
};

export const problemSetBySlugQueryOptions = problemSetSlug =>
  queryOptions({
    queryKey: ['problem-set-by-slug', problemSetSlug],
    queryFn: () => problemSetAPI.getProblemSetBySlug(problemSetSlug),
  });

export const createProblemSetMutationOptions = () => ({
  mutationFn: async data => {
    try {
      await problemSetAPI.createProblemSet(getToken(), data);
    } catch (error) {
      if (error.type === ProblemSetErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: error.message });
      }
      if (error.type === ProblemSetErrors.ArchiveSlugNotFound) {
        throw new SubmissionError({ archiveSlug: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(problemSetsQueryOptions());
  },
});

export const updateProblemSetMutationOptions = (problemSetJid, problemSetSlug) => ({
  mutationFn: async data => {
    try {
      await problemSetAPI.updateProblemSet(getToken(), problemSetJid, data);
    } catch (error) {
      if (error.type === ProblemSetErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: error.message });
      }
      if (error.type === ProblemSetErrors.ArchiveSlugNotFound) {
        throw new SubmissionError({ archiveSlug: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(problemSetsQueryOptions());
    queryClient.invalidateQueries(problemSetBySlugQueryOptions(problemSetSlug));
  },
});

export const searchProblemSetQueryOptions = contestJid =>
  queryOptions({
    queryKey: ['problem-set-by-contest-jid', contestJid],
    queryFn: async () => {
      if (!isTrainingEnabled()) {
        return null;
      }
      try {
        return await problemSetAPI.searchProblemSet(contestJid);
      } catch (error) {
        if (error instanceof NotFoundError || error instanceof RemoteError) {
          return null;
        }
        throw error;
      }
    },
  });

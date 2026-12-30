import { queryOptions } from '@tanstack/react-query';
import { FORM_ERROR } from 'final-form';

import { ProblemErrors } from '../api/problem';
import { problemVersionAPI } from '../api/problemVersion';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';
import { problemQueryOptions } from './problem';

// Committing, rebasing, discarding and restoring all change the files that the problem's other queries read,
// so each mutation invalidates the problem and, with it, everything inside it.
const invalidateProblem = problemJid => () => {
  queryClient.invalidateQueries(problemQueryOptions(problemJid));
};

export const problemVersionsQueryOptions = problemJid =>
  queryOptions({
    queryKey: ['problem', problemJid, 'versions'],
    queryFn: () => problemVersionAPI.getVersions(getToken(), problemJid),
  });

export const problemHasVersionLocalChangesQueryOptions = problemJid =>
  queryOptions({
    queryKey: ['problem', problemJid, 'versions', 'local', 'exists'],
    queryFn: () => problemVersionAPI.hasVersionLocalChanges(getToken(), problemJid),
  });

export const restoreProblemVersionMutationOptions = problemJid => ({
  mutationFn: versionHash => problemVersionAPI.restoreVersion(getToken(), problemJid, versionHash),
  onSuccess: invalidateProblem(problemJid),
});

export const commitProblemVersionLocalChangesMutationOptions = problemJid => ({
  mutationFn: async data => {
    try {
      return await problemVersionAPI.commitVersionLocalChanges(getToken(), problemJid, data);
    } catch (error) {
      if (
        error.type === ProblemErrors.VersionLocalChangesOutdated ||
        error.type === ProblemErrors.VersionLocalChangesConflict
      ) {
        throw new SubmissionError({ [FORM_ERROR]: error.message });
      }
      throw error;
    }
  },
  onSuccess: invalidateProblem(problemJid),
});

export const rebaseProblemVersionLocalChangesMutationOptions = problemJid => ({
  mutationFn: () => problemVersionAPI.rebaseVersionLocalChanges(getToken(), problemJid),
  onSuccess: invalidateProblem(problemJid),
});

export const discardProblemVersionLocalChangesMutationOptions = problemJid => ({
  mutationFn: () => problemVersionAPI.discardVersionLocalChanges(getToken(), problemJid),
  onSuccess: invalidateProblem(problemJid),
});

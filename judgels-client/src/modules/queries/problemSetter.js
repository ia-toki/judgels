import { queryOptions } from '@tanstack/react-query';
import { FORM_ERROR } from 'final-form';

import { ProblemErrors } from '../api/problem';
import { problemSetterAPI } from '../api/problemSetter';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const problemSettersQueryOptions = problemJid =>
  queryOptions({
    queryKey: ['problem', problemJid, 'setters'],
    queryFn: () => problemSetterAPI.getSetters(getToken(), problemJid),
  });

export const setProblemSettersMutationOptions = problemJid => ({
  mutationFn: async setterUsernamesMap => {
    try {
      return await problemSetterAPI.setSetters(getToken(), problemJid, setterUsernamesMap);
    } catch (error) {
      if (error.type === ProblemErrors.SetterUsernamesNotFound) {
        throw new SubmissionError({ [FORM_ERROR]: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(problemSettersQueryOptions(problemJid));
  },
});

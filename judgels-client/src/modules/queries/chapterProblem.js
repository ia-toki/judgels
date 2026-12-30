import { queryOptions } from '@tanstack/react-query';

import { ChapterErrors } from '../api/chapter';
import { chapterProblemAPI } from '../api/chapterProblem';
import { ProblemErrors } from '../api/problem';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const chapterProblemsQueryOptions = chapterJid =>
  queryOptions({
    queryKey: ['chapter', chapterJid, 'problems'],
    queryFn: () => chapterProblemAPI.getProblems(getToken(), chapterJid),
  });

export const chapterProblemWorksheetQueryOptions = (chapterJid, problemAlias, params) => {
  const { language } = params || {};
  return queryOptions({
    queryKey: ['chapter', chapterJid, 'problem', problemAlias, 'worksheet', ...(params ? [params] : [])],
    queryFn: () => chapterProblemAPI.getProblemWorksheet(getToken(), chapterJid, problemAlias, language),
  });
};

export const setChapterProblemsMutationOptions = chapterJid => ({
  mutationFn: async data => {
    try {
      return await chapterProblemAPI.setProblems(getToken(), chapterJid, data);
    } catch (error) {
      if (error.type === ChapterErrors.ProblemSlugsNotAllowed) {
        throw new SubmissionError({ problems: error.message });
      }
      if (error.type === ChapterErrors.ProblemSlugsAlreadyUsed) {
        throw new SubmissionError({ problems: error.message });
      }
      if (error.type === ProblemErrors.TypesMismatched) {
        throw new SubmissionError({ problems: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(chapterProblemsQueryOptions(chapterJid));
  },
});

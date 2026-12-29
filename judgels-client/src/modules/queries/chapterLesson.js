import { queryOptions } from '@tanstack/react-query';

import { ChapterErrors } from '../api/chapter';
import { chapterLessonAPI } from '../api/chapterLesson';
import { BadRequestError } from '../api/error';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const chapterLessonsQueryOptions = chapterJid =>
  queryOptions({
    queryKey: ['chapter', chapterJid, 'lessons'],
    queryFn: () => chapterLessonAPI.getLessons(getToken(), chapterJid),
  });

export const chapterLessonStatementQueryOptions = (chapterJid, lessonAlias, params) => {
  const { language } = params || {};
  return queryOptions({
    queryKey: ['chapter', chapterJid, 'lesson', lessonAlias, 'statement', ...(params ? [params] : [])],
    queryFn: () => chapterLessonAPI.getLessonStatement(getToken(), chapterJid, lessonAlias, language),
  });
};

export const setChapterLessonsMutationOptions = chapterJid => ({
  mutationFn: async data => {
    try {
      return await chapterLessonAPI.setLessons(getToken(), chapterJid, data);
    } catch (error) {
      if (error instanceof BadRequestError && error.message === ChapterErrors.LessonSlugsNotAllowed) {
        throw new SubmissionError({ lessons: 'Lessons not found/allowed: ' + error.args.slugs });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(chapterLessonsQueryOptions(chapterJid));
  },
});

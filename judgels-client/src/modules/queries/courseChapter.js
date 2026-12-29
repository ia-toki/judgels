import { queryOptions } from '@tanstack/react-query';

import { CourseErrors } from '../api/course';
import { courseChapterAPI } from '../api/courseChapter';
import { BadRequestError } from '../api/error';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const courseChaptersQueryOptions = courseJid =>
  queryOptions({
    queryKey: ['course', courseJid, 'chapters'],
    queryFn: () => courseChapterAPI.getChapters(getToken(), courseJid),
  });

export const setCourseChaptersMutationOptions = courseJid => ({
  mutationFn: async data => {
    try {
      return await courseChapterAPI.setChapters(getToken(), courseJid, data);
    } catch (error) {
      if (error instanceof BadRequestError && error.message === CourseErrors.ChapterSlugsNotFound) {
        throw new SubmissionError({ chapters: 'Chapters not found: ' + error.args.slugs });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(courseChaptersQueryOptions(courseJid));
  },
});

export const courseChapterQueryOptions = (courseJid, chapterAlias) =>
  queryOptions({
    queryKey: ['course', courseJid, 'chapter', chapterAlias],
    queryFn: () => courseChapterAPI.getChapter(getToken(), courseJid, chapterAlias),
  });

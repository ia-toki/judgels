import { queryOptions } from '@tanstack/react-query';

import { ChapterErrors, chapterAPI } from '../api/chapter';
import { BadRequestError } from '../api/error';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const chaptersQueryOptions = () =>
  queryOptions({
    queryKey: ['chapters'],
    queryFn: () => chapterAPI.getChapters(getToken()),
  });

export const chapterBySlugQueryOptions = chapterSlug =>
  queryOptions({
    ...chaptersQueryOptions(),
    select: response => response.data.find(c => c.slug === chapterSlug),
  });

export const createChapterMutationOptions = () => ({
  mutationFn: async data => {
    try {
      return await chapterAPI.createChapter(getToken(), data);
    } catch (error) {
      if (error instanceof BadRequestError && error.message === ChapterErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: 'Slug already exists' });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(chaptersQueryOptions());
  },
});

export const updateChapterMutationOptions = chapterJid => ({
  mutationFn: async data => {
    try {
      return await chapterAPI.updateChapter(getToken(), chapterJid, data);
    } catch (error) {
      if (error instanceof BadRequestError && error.message === ChapterErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: 'Slug already exists' });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(chaptersQueryOptions());
  },
});

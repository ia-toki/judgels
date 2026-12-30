import { queryOptions } from '@tanstack/react-query';

import { CourseErrors, courseAPI } from '../api/course';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const coursesQueryOptions = () =>
  queryOptions({
    queryKey: ['courses'],
    queryFn: () => courseAPI.getCourses(getToken()),
  });

export const courseBySlugQueryOptions = courseSlug =>
  queryOptions({
    queryKey: ['course-by-slug', courseSlug],
    queryFn: () => courseAPI.getCourseBySlug(getToken(), courseSlug),
  });

export const createCourseMutationOptions = () => ({
  mutationFn: async data => {
    try {
      await courseAPI.createCourse(getToken(), data);
    } catch (error) {
      if (error.type === CourseErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(coursesQueryOptions());
  },
});

export const updateCourseMutationOptions = (courseJid, courseSlug) => ({
  mutationFn: async data => {
    try {
      await courseAPI.updateCourse(getToken(), courseJid, data);
    } catch (error) {
      if (error.type === CourseErrors.SlugAlreadyExists) {
        throw new SubmissionError({ slug: error.message });
      }
      throw error;
    }
  },
  onSuccess: () => {
    queryClient.invalidateQueries(coursesQueryOptions());
    queryClient.invalidateQueries(courseBySlugQueryOptions(courseSlug));
  },
});

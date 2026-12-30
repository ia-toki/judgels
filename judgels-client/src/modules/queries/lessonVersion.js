import { queryOptions } from '@tanstack/react-query';
import { FORM_ERROR } from 'final-form';

import { LessonErrors } from '../api/lesson';
import { lessonVersionAPI } from '../api/lessonVersion';
import { SubmissionError } from '../form/submissionError';
import { queryClient } from '../queryClient';
import { getToken } from '../session';
import { lessonQueryOptions } from './lesson';

// Committing, rebasing, discarding and restoring all change the files that the lesson's other queries read,
// so each mutation invalidates the lesson and, with it, everything inside it.
const invalidateLesson = lessonJid => () => {
  queryClient.invalidateQueries(lessonQueryOptions(lessonJid));
};

export const lessonVersionsQueryOptions = lessonJid =>
  queryOptions({
    queryKey: ['lesson', lessonJid, 'versions'],
    queryFn: () => lessonVersionAPI.getVersions(getToken(), lessonJid),
  });

export const lessonHasVersionLocalChangesQueryOptions = lessonJid =>
  queryOptions({
    queryKey: ['lesson', lessonJid, 'versions', 'local', 'exists'],
    queryFn: () => lessonVersionAPI.hasVersionLocalChanges(getToken(), lessonJid),
  });

export const restoreLessonVersionMutationOptions = lessonJid => ({
  mutationFn: versionHash => lessonVersionAPI.restoreVersion(getToken(), lessonJid, versionHash),
  onSuccess: invalidateLesson(lessonJid),
});

export const commitLessonVersionLocalChangesMutationOptions = lessonJid => ({
  mutationFn: async data => {
    try {
      return await lessonVersionAPI.commitVersionLocalChanges(getToken(), lessonJid, data);
    } catch (error) {
      if (
        error.type === LessonErrors.VersionLocalChangesOutdated ||
        error.type === LessonErrors.VersionLocalChangesConflict
      ) {
        throw new SubmissionError({ [FORM_ERROR]: error.message });
      }
      throw error;
    }
  },
  onSuccess: invalidateLesson(lessonJid),
});

export const rebaseLessonVersionLocalChangesMutationOptions = lessonJid => ({
  mutationFn: () => lessonVersionAPI.rebaseVersionLocalChanges(getToken(), lessonJid),
  onSuccess: invalidateLesson(lessonJid),
});

export const discardLessonVersionLocalChangesMutationOptions = lessonJid => ({
  mutationFn: () => lessonVersionAPI.discardVersionLocalChanges(getToken(), lessonJid),
  onSuccess: invalidateLesson(lessonJid),
});

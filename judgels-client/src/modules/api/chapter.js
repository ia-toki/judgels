import { APP_CONFIG } from '../../conf';
import { get, post } from './http';

export const ChapterErrors = {
  SlugAlreadyExists: 'ChapterSlugAlreadyExists',
  LessonSlugsNotAllowed: 'ChapterLessonSlugsNotAllowed',
  ProblemSlugsNotAllowed: 'ChapterProblemSlugsNotAllowed',
  ProblemSlugsAlreadyUsed: 'ChapterProblemSlugsAlreadyUsed',
};

export const baseChaptersURL = `${APP_CONFIG.apiUrl}/v2/chapters`;

export function baseChapterURL(chapterJid) {
  return `${baseChaptersURL}/${chapterJid}`;
}

export const chapterAPI = {
  createChapter: (token, data) => {
    return post(baseChaptersURL, token, data);
  },

  updateChapter: (token, chapterJid, data) => {
    return post(`${baseChapterURL(chapterJid)}`, token, data);
  },

  getChapters: token => {
    return get(baseChaptersURL, token);
  },
};

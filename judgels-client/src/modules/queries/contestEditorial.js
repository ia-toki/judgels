import { queryOptions } from '@tanstack/react-query';

import { contestEditorialAPI } from '../api/contestEditorial';
import { getToken } from '../session';

export const contestEditorialQueryOptions = (contestJid, params) => {
  const { language } = params || {};
  return queryOptions({
    queryKey: ['contest', contestJid, 'editorial', ...(params ? [params] : [])],
    queryFn: () => contestEditorialAPI.getEditorial(getToken(), contestJid, language),
  });
};

import { queryOptions } from '@tanstack/react-query';

import { userAPI } from '../api/user';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const userQueryOptions = userJid =>
  queryOptions({
    queryKey: ['user', userJid],
    queryFn: () => userAPI.getUser(getToken(), userJid),
  });

export const userByUsernameQueryOptions = username =>
  queryOptions({
    queryKey: ['user-by-username', username],
    queryFn: () => userAPI.getUserByUsername(getToken(), username),
  });

export const usersQueryOptions = params => {
  const { term, page, orderBy, orderDir } = params || {};
  return queryOptions({
    queryKey: ['users', ...(params ? [params] : [])],
    queryFn: () => userAPI.getUsers(getToken(), term, page, orderBy, orderDir),
  });
};

export const importUsersMutationOptions = () => ({
  mutationFn: csv => userAPI.importUsers(getToken(), csv),
  onSuccess: () => {
    queryClient.invalidateQueries(usersQueryOptions());
  },
});

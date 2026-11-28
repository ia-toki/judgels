import { queryOptions } from '@tanstack/react-query';

import { userRoleAPI } from '../api/userRole';
import { queryClient } from '../queryClient';
import { getToken } from '../session';

export const userRolesQueryOptions = params => {
  const { roles, term, page } = params || {};
  return queryOptions({
    queryKey: ['user-roles', ...(params ? [params] : [])],
    queryFn: () => userRoleAPI.getRoles(getToken(), roles, term, page),
  });
};

export const addUserRolesMutationOptions = () => ({
  mutationFn: ({ usernames, roles }) => userRoleAPI.addRoles(getToken(), usernames, roles),
  onSuccess: () => {
    queryClient.invalidateQueries(userRolesQueryOptions());
  },
});

export const setUserRolesMutationOptions = userJid => ({
  mutationFn: roles => userRoleAPI.setRoles(getToken(), userJid, roles),
  onSuccess: () => {
    queryClient.invalidateQueries(userRolesQueryOptions());
  },
});

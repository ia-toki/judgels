import { queryOptions } from '@tanstack/react-query';

import { profileAPI } from '../api/profile';

export const profileByUsernameQueryOptions = username =>
  queryOptions({
    queryKey: ['profile-by-username', username],
    queryFn: () => profileAPI.getProfileByUsername(username),
  });

export const profileQueryOptions = userJid =>
  queryOptions({
    queryKey: ['profile', userJid],
    queryFn: () => profileAPI.getProfile(userJid),
  });

export const topRatedProfilesQueryOptions = params => {
  const { page, pageSize } = params || {};
  return queryOptions({
    queryKey: ['profiles', ...(params ? [params] : [])],
    queryFn: () => profileAPI.getTopRatedProfiles(page, pageSize),
  });
};

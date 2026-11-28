import { Flex } from '@blueprintjs/labs';
import { useQuery, useSuspenseQuery } from '@tanstack/react-query';
import { Navigate, useLocation } from '@tanstack/react-router';

import { ContentCard } from '../../../../../components/ContentCard/ContentCard';
import { LoadingState } from '../../../../../components/LoadingState/LoadingState';
import Pagination from '../../../../../components/Pagination/Pagination';
import { adminRoles, isSystemAdmin } from '../../../../../modules/api/userRole';
import { userRolesQueryOptions } from '../../../../../modules/queries/userRole';
import { userWebConfigQueryOptions } from '../../../../../modules/queries/userWeb';
import { RolesTopbar } from '../../RolesTopbar/RolesTopbar';
import { RolesSection } from '../RolesSection/RolesSection';

import { RolesActions } from '../../RolesActions/RolesActions';

const PAGE_SIZE = 20;

export default function RolesPage() {
  const {
    data: { roles },
  } = useSuspenseQuery(userWebConfigQueryOptions());

  if (!isSystemAdmin(roles)) {
    return <Navigate to="/admin/roles/problem-writers" replace />;
  }
  return <AdminRoles />;
}

function AdminRoles() {
  const location = useLocation();
  const page = location.search.page;

  const { data: response } = useQuery(userRolesQueryOptions({ roles: adminRoles, page }));

  return (
    <ContentCard title="Roles" action={<RolesActions />}>
      <Flex flexDirection="column" gap={5}>
        <RolesTopbar activeItemPath="/admin/roles/admins" />
        {response ? <RolesSection roles={response} /> : <LoadingState />}
        {response && <Pagination pageSize={PAGE_SIZE} totalCount={response.data.totalCount} />}
      </Flex>
    </ContentCard>
  );
}

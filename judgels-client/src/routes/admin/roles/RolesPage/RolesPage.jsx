import { Flex } from '@blueprintjs/labs';
import { useQuery } from '@tanstack/react-query';
import { useLocation } from '@tanstack/react-router';

import { ContentCard } from '../../../../components/ContentCard/ContentCard';
import { LoadingState } from '../../../../components/LoadingState/LoadingState';
import Pagination from '../../../../components/Pagination/Pagination';
import { adminRoles } from '../../../../modules/api/userRole';
import { userRolesQueryOptions } from '../../../../modules/queries/userRole';
import { RoleAddDialog } from '../RoleAddDialog/RoleAddDialog';
import { RolesSection } from '../RolesSection/RolesSection';

const PAGE_SIZE = 20;

export default function RolesPage() {
  const location = useLocation();
  const page = location.search.page;

  const { data: response } = useQuery(userRolesQueryOptions({ roles: adminRoles, page }));

  return (
    <ContentCard title="Roles" action={<RoleAddDialog />}>
      <Flex flexDirection="column" gap={5}>
        {response ? <RolesSection roles={response} /> : <LoadingState />}
        {response && <Pagination pageSize={PAGE_SIZE} totalCount={response.data.totalCount} />}
      </Flex>
    </ContentCard>
  );
}

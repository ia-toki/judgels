import { useSuspenseQuery } from '@tanstack/react-query';

import { ActionButtons } from '../../../../components/ActionButtons/ActionButtons';
import { isProblemAdmin, isSystemAdmin } from '../../../../modules/api/userRole';
import { userWebConfigQueryOptions } from '../../../../modules/queries/userWeb';
import { RoleAddDialog } from '../admins/RoleAddDialog/RoleAddDialog';
import { ProblemWriterAddDialog } from '../problemWriters/ProblemWriterAddDialog/ProblemWriterAddDialog';

export function RolesActions() {
  const {
    data: { roles },
  } = useSuspenseQuery(userWebConfigQueryOptions());

  return (
    <ActionButtons justifyContent="end">
      {isSystemAdmin(roles) && <RoleAddDialog />}
      {isProblemAdmin(roles) && <ProblemWriterAddDialog />}
    </ActionButtons>
  );
}

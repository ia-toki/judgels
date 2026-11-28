import { Alert, Button, HTMLTable, Intent, Tag } from '@blueprintjs/core';
import { Edit, Trash } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { ActionButtons } from '../../../../../components/ActionButtons/ActionButtons';
import { UserRef } from '../../../../../components/UserRef/UserRef';
import { adminRoles } from '../../../../../modules/api/userRole';
import { setUserRolesMutationOptions } from '../../../../../modules/queries/userRole';
import { useSession } from '../../../../../modules/session';
import { getRoleFields } from '../RoleCheckboxes/RoleCheckboxes';
import { RoleEditDialog } from '../RoleEditDialog/RoleEditDialog';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function RolesSection({ roles }) {
  const { user: actor } = useSession();

  const [userToEdit, setUserToEdit] = useState(undefined);
  const [userToRemove, setUserToRemove] = useState(undefined);

  const removeRoleMutation = useMutation(setUserRolesMutationOptions(userToRemove?.userJid));

  const roleFields = getRoleFields();
  const { data, profilesMap } = roles;
  const users = data.page.map(({ userJid, roles }) => ({
    userJid,
    roles,
    profile: profilesMap[userJid],
    username: profilesMap[userJid]?.username ?? userJid,
    isSelf: userJid === actor?.jid,
  }));

  const removeUser = async () => {
    await removeRoleMutation.mutateAsync(userToRemove.roles.filter(role => !adminRoles.includes(role)));
    toastActions.showSuccessToast('Roles removed.');
    setUserToRemove(undefined);
  };

  const renderActions = user => (
    <ActionButtons flexWrap="nowrap">
      <Button small minimal icon={<Edit />} aria-label={`Edit ${user.username}`} onClick={() => setUserToEdit(user)} />
      <Button
        small
        minimal
        intent={Intent.DANGER}
        icon={<Trash />}
        disabled={user.isSelf}
        title={user.isSelf ? 'You cannot remove your own roles.' : undefined}
        aria-label={`Remove ${user.username}`}
        onClick={() => setUserToRemove(user)}
      />
    </ActionButtons>
  );

  const renderRow = user => (
    <tr key={user.userJid}>
      <td>{user.profile ? <UserRef profile={user.profile} /> : user.username}</td>
      {roleFields.map(({ role }) => (
        <td key={role}>{user.roles.includes(role) && <Tag intent={Intent.DANGER}>ADMIN</Tag>}</td>
      ))}
      <td className="col-fit">{renderActions(user)}</td>
    </tr>
  );

  return (
    <Flex flexDirection="column" gap={2}>
      <HTMLTable striped className="table-list">
        <thead>
          <tr>
            <th>User</th>
            {roleFields.map(({ role, label }) => (
              <th key={role}>{label}</th>
            ))}
            <th />
          </tr>
        </thead>
        <tbody>{users.map(renderRow)}</tbody>
      </HTMLTable>

      <RoleEditDialog user={userToEdit} onClose={() => setUserToEdit(undefined)} />

      <Alert
        isOpen={userToRemove !== undefined}
        intent={Intent.DANGER}
        icon={<Trash />}
        confirmButtonText="Remove"
        cancelButtonText="Cancel"
        loading={removeRoleMutation.isPending}
        onConfirm={removeUser}
        onCancel={() => setUserToRemove(undefined)}
      >
        {userToRemove && `Remove all admin roles from ${userToRemove.username}?`}
      </Alert>
    </Flex>
  );
}

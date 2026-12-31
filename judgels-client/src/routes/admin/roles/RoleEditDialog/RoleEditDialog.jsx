import { Button, Classes, Dialog, FormGroup, Intent } from '@blueprintjs/core';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { UserRole, adminRoles } from '../../../../modules/api/userRole';
import { addUserRolesMutationOptions, removeUserRolesMutationOptions } from '../../../../modules/queries/userRole';
import { RoleCheckboxes, getRoleFields } from '../RoleCheckboxes/RoleCheckboxes';

import * as toastActions from '../../../../modules/toast/toastActions';

export function RoleEditDialog({ user, onClose }) {
  return (
    <Dialog isOpen={user !== undefined} onClose={onClose} title={user && `Edit roles of ${user.username}`}>
      {user && <RoleEditForm key={user.userJid} user={user} onClose={onClose} />}
    </Dialog>
  );
}

function RoleEditForm({ user, onClose }) {
  const [checked, setChecked] = useState(() =>
    Object.fromEntries(getRoleFields().map(({ role }) => [role, user.roles.includes(role)]))
  );

  const addRolesMutation = useMutation(addUserRolesMutationOptions());
  const removeRolesMutation = useMutation(removeUserRolesMutationOptions());
  const isSaving = addRolesMutation.isPending || removeRolesMutation.isPending;

  const shownRoles = getRoleFields().map(({ role }) => role);
  const rolesToAdd = shownRoles.filter(role => checked[role] && !user.roles.includes(role));
  const rolesToRemove = shownRoles.filter(role => !checked[role] && user.roles.includes(role));
  const isRemoving =
    rolesToAdd.length === 0 &&
    adminRoles.filter(role => user.roles.includes(role)).every(role => rolesToRemove.includes(role));

  const save = async () => {
    const usernames = [user.username];
    if (rolesToAdd.length > 0) {
      await addRolesMutation.mutateAsync({ usernames, roles: rolesToAdd });
    }
    if (rolesToRemove.length > 0) {
      await removeRolesMutation.mutateAsync({ usernames, roles: rolesToRemove });
    }
    toastActions.showSuccessToast(isRemoving ? 'Roles removed.' : 'Roles updated.');
    onClose();
  };

  return (
    <>
      <div className={Classes.DIALOG_BODY}>
        <FormGroup label="Roles">
          <RoleCheckboxes
            value={checked}
            onChange={setChecked}
            disabledRoles={user.isSelf ? [UserRole.SystemAdmin] : []}
          />
        </FormGroup>
      </div>
      <div className={Classes.DIALOG_FOOTER}>
        <div className={Classes.DIALOG_FOOTER_ACTIONS}>
          <Button text="Cancel" disabled={isSaving} onClick={onClose} />
          <Button
            text={isRemoving ? 'Remove all admin roles' : 'Save'}
            intent={isRemoving ? Intent.DANGER : Intent.PRIMARY}
            loading={isSaving}
            disabled={rolesToAdd.length === 0 && rolesToRemove.length === 0}
            onClick={save}
          />
        </div>
      </div>
    </>
  );
}

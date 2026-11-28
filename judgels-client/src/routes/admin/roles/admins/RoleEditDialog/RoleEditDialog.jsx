import { Button, Classes, Dialog, FormGroup, Intent } from '@blueprintjs/core';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { UserRole, adminRoles } from '../../../../../modules/api/userRole';
import { setUserRolesMutationOptions } from '../../../../../modules/queries/userRole';
import { RoleCheckboxes, getRoleFields } from '../RoleCheckboxes/RoleCheckboxes';

import * as toastActions from '../../../../../modules/toast/toastActions';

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

  const setRoleMutation = useMutation(setUserRolesMutationOptions(user.userJid));

  const shownRoles = getRoleFields().map(({ role }) => role);
  const roles = [...user.roles.filter(role => !shownRoles.includes(role)), ...shownRoles.filter(role => checked[role])];
  const isRemoving = !roles.some(role => adminRoles.includes(role));

  const save = async () => {
    await setRoleMutation.mutateAsync(roles);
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
          <Button text="Cancel" disabled={setRoleMutation.isPending} onClick={onClose} />
          <Button
            text={isRemoving ? 'Remove all admin roles' : 'Save'}
            intent={isRemoving ? Intent.DANGER : Intent.PRIMARY}
            loading={setRoleMutation.isPending}
            onClick={save}
          />
        </div>
      </div>
    </>
  );
}

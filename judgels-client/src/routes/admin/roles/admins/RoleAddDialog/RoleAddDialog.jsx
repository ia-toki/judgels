import { Button, Callout, Classes, Dialog, FormGroup, Intent } from '@blueprintjs/core';
import { Plus } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Field, Form } from 'react-final-form';

import { FormTextArea } from '../../../../../components/forms/FormTextArea/FormTextArea';
import { parseUsernames } from '../../../../../components/forms/UsernamesEditForm/UsernamesEditForm';
import { Required } from '../../../../../components/forms/validations';
import { addUserRolesMutationOptions } from '../../../../../modules/queries/userRole';
import { RoleCheckboxes } from '../RoleCheckboxes/RoleCheckboxes';

import * as toastActions from '../../../../../modules/toast/toastActions';

const usernamesField = {
  name: 'usernames',
  label: 'Usernames',
  labelHelper: '(one username per line)',
  rows: 6,
  isCode: true,
  validate: Required,
  autoFocus: true,
};

const initialValues = { roles: {} };

export function RoleAddDialog() {
  const [isOpen, setIsOpen] = useState(false);
  const [error, setError] = useState(undefined);

  const addRolesMutation = useMutation(addUserRolesMutationOptions());

  const open = () => setIsOpen(true);
  const close = () => {
    setIsOpen(false);
    setError(undefined);
  };

  const addAdmins = async (values, form) => {
    const usernames = parseUsernames(values.usernames);
    const roles = Object.entries(values.roles)
      .filter(([, checked]) => checked)
      .map(([role]) => role);
    const { addedProfilesMap, unknownUsernames } = await addRolesMutation.mutateAsync({ usernames, roles });

    if (Object.keys(addedProfilesMap).length > 0) {
      toastActions.showSuccessToast('Admins added.');
    } else if (unknownUsernames.length < usernames.length) {
      toastActions.showToast('Users already have the roles.');
    }
    if (unknownUsernames.length === 0) {
      close();
    } else {
      form.change('usernames', unknownUsernames.join('\n'));
      setError(`Users not found: ${unknownUsernames.join(', ')}`);
    }
  };

  return (
    <>
      <Button small intent={Intent.PRIMARY} icon={<Plus />} onClick={open}>
        Add admins
      </Button>
      <Dialog isOpen={isOpen} onClose={close} title="Add admins" canOutsideClickClose={false} enforceFocus={false}>
        <Form onSubmit={addAdmins} initialValues={initialValues}>
          {({ handleSubmit, submitting, values }) => (
            <form onSubmit={handleSubmit}>
              <Flex className={Classes.DIALOG_BODY} flexDirection="column" gap={4}>
                {error && <Callout intent={Intent.DANGER}>{error}</Callout>}
                <div>
                  <Field component={FormTextArea} {...usernamesField} />
                  <FormGroup label="Roles">
                    <Field name="roles">
                      {({ input }) => <RoleCheckboxes value={input.value} onChange={input.onChange} />}
                    </Field>
                  </FormGroup>
                </div>
              </Flex>
              <div className={Classes.DIALOG_FOOTER}>
                <div className={Classes.DIALOG_FOOTER_ACTIONS}>
                  <Button text="Cancel" disabled={submitting} onClick={close} />
                  <Button
                    type="submit"
                    text="Submit"
                    intent={Intent.PRIMARY}
                    loading={submitting}
                    disabled={!Object.values(values.roles).some(checked => checked)}
                  />
                </div>
              </div>
            </form>
          )}
        </Form>
      </Dialog>
    </>
  );
}

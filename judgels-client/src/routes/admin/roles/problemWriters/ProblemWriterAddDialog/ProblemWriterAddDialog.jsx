import { Button, Callout, Classes, Dialog, Intent } from '@blueprintjs/core';
import { Plus } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Field, Form } from 'react-final-form';

import { FormTextArea } from '../../../../../components/forms/FormTextArea/FormTextArea';
import { parseUsernames } from '../../../../../components/forms/UsernamesEditForm/UsernamesEditForm';
import { Required } from '../../../../../components/forms/validations';
import { UserRole } from '../../../../../modules/api/userRole';
import { addUserRolesMutationOptions } from '../../../../../modules/queries/userRole';

import * as toastActions from '../../../../../modules/toast/toastActions';

const MAX_ADDED_WRITERS = 100;

function validateUsernames(text) {
  return (
    Required(text) ||
    (parseUsernames(text).length > MAX_ADDED_WRITERS ? `At most ${MAX_ADDED_WRITERS} users at once` : undefined)
  );
}

const usernamesField = {
  name: 'usernames',
  label: 'Usernames',
  labelHelper: '(one username per line)',
  rows: 6,
  isCode: true,
  validate: validateUsernames,
  autoFocus: true,
};

export function ProblemWriterAddDialog() {
  const [isOpen, setIsOpen] = useState(false);
  const [error, setError] = useState(undefined);

  const addRolesMutation = useMutation(addUserRolesMutationOptions());

  const open = () => setIsOpen(true);
  const close = () => {
    setIsOpen(false);
    setError(undefined);
  };

  const addWriters = async (values, form) => {
    const usernames = parseUsernames(values.usernames);
    const { addedUserProfilesMap } = await addRolesMutation.mutateAsync({
      usernames,
      roles: [UserRole.ProblemWriter],
    });

    const notFound = usernames.filter(username => !addedUserProfilesMap[username]);
    if (notFound.length < usernames.length) {
      toastActions.showSuccessToast('Problem writers added.');
    }
    if (notFound.length === 0) {
      close();
    } else {
      form.change('usernames', notFound.join('\n'));
      setError(`User not found: ${notFound.join(', ')}.`);
    }
  };

  return (
    <>
      <Button small icon={<Plus />} onClick={open}>
        Add problem writers
      </Button>
      <Dialog
        isOpen={isOpen}
        onClose={close}
        title="Add problem writers"
        canOutsideClickClose={false}
        enforceFocus={false}
      >
        <Form onSubmit={addWriters}>
          {({ handleSubmit, submitting }) => (
            <form onSubmit={handleSubmit}>
              <Flex className={Classes.DIALOG_BODY} flexDirection="column" gap={4}>
                {error && <Callout intent={Intent.DANGER}>{error}</Callout>}
                <Field component={FormTextArea} {...usernamesField} />
              </Flex>
              <div className={Classes.DIALOG_FOOTER}>
                <div className={Classes.DIALOG_FOOTER_ACTIONS}>
                  <Button text="Cancel" disabled={submitting} onClick={close} />
                  <Button type="submit" text="Submit" intent={Intent.PRIMARY} loading={submitting} />
                </div>
              </div>
            </form>
          )}
        </Form>
      </Dialog>
    </>
  );
}

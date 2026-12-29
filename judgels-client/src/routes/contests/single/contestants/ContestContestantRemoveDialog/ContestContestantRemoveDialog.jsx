import { Button, Classes, Dialog, Intent } from '@blueprintjs/core';
import { Trash } from '@blueprintjs/icons';
import { useMutation } from '@tanstack/react-query';
import classNames from 'classnames';
import { useState } from 'react';

import { removeContestContestantsMutationOptions } from '../../../../../modules/queries/contestContestant';
import ContestContestantRemoveForm from '../ContestContestantRemoveForm/ContestContestantRemoveForm';
import { ContestContestantRemoveResultTable } from '../ContestContestantRemoveResultTable/ContestContestantRemoveResultTable';

import * as toastActions from '../../../../../modules/toast/toastActions';

import '../../components/ContestUserDialog.scss';

export function ContestContestantRemoveDialog({ contest }) {
  const [isDialogOpen, setIsDialogOpen] = useState(false);
  const [submitted, setSubmitted] = useState(undefined);

  const removeContestantsMutation = useMutation(removeContestContestantsMutationOptions(contest.jid));

  const toggleDialog = () => {
    setIsDialogOpen(open => !open);
    setSubmitted(undefined);
  };

  const renderDialogForm = (fields, submitButton) => (
    <>
      <div className={classNames(Classes.DIALOG_BODY, 'contest-user-dialog__body')}>{fields}</div>
      <div className={Classes.DIALOG_FOOTER}>
        <div className={Classes.DIALOG_FOOTER_ACTIONS}>
          <Button text="Cancel" onClick={toggleDialog} />
          {submitButton}
        </div>
      </div>
    </>
  );

  const removeContestants = async data => {
    const usernames = data.usernames
      .split('\n')
      .filter(s => s.length > 0)
      .map(s => s.trim());
    const response = await removeContestantsMutation.mutateAsync(usernames);
    if (response.notMemberUsernames.length === 0 && response.unknownUsernames.length === 0) {
      toastActions.showSuccessToast('Contestants removed.');
      setIsDialogOpen(false);
    } else {
      setSubmitted(response);
    }
  };

  const renderDialogRemoveResultTable = () => {
    const { removedProfilesMap, notMemberUsernames, unknownUsernames } = submitted;
    return (
      <>
        <div className={classNames(Classes.DIALOG_BODY, 'contest-user-dialog__result-body')}>
          <ContestContestantRemoveResultTable
            removedProfilesMap={removedProfilesMap}
            notMemberUsernames={notMemberUsernames}
            unknownUsernames={unknownUsernames}
          />
        </div>
        <div className={Classes.DIALOG_FOOTER}>
          <div className={Classes.DIALOG_FOOTER_ACTIONS}>
            <Button text="Done" intent={Intent.PRIMARY} onClick={toggleDialog} />
          </div>
        </div>
      </>
    );
  };

  const dialogBody =
    submitted !== undefined ? (
      renderDialogRemoveResultTable()
    ) : (
      <ContestContestantRemoveForm renderFormComponents={renderDialogForm} onSubmit={removeContestants} />
    );
  const dialogTitle = submitted !== undefined ? 'Remove contestants results' : 'Remove contestants';

  return (
    <>
      <Button small intent={Intent.DANGER} icon={<Trash />} onClick={toggleDialog} disabled={isDialogOpen}>
        Remove contestants
      </Button>
      <Dialog
        isOpen={isDialogOpen}
        onClose={toggleDialog}
        title={dialogTitle}
        canOutsideClickClose={false}
        enforceFocus={false}
      >
        {dialogBody}
      </Dialog>
    </>
  );
}

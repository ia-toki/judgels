import { Button, Classes, Dialog, Intent } from '@blueprintjs/core';
import { Plus } from '@blueprintjs/icons';
import { useMutation } from '@tanstack/react-query';
import classNames from 'classnames';
import { useState } from 'react';

import { SupervisorManagementPermission } from '../../../../../modules/api/contestSupervisor';
import { addContestSupervisorsMutationOptions } from '../../../../../modules/queries/contestSupervisor';
import ContestSupervisorAddForm from '../ContestSupervisorAddForm/ContestSupervisorAddForm';
import { ContestSupervisorAddResultTable } from '../ContestSupervisorAddResultTable/ContestSupervisorAddResultTable';

import * as toastActions from '../../../../../modules/toast/toastActions';

import '../../components/ContestUserDialog.scss';

export function ContestSupervisorAddDialog({ contest }) {
  const [isDialogOpen, setIsDialogOpen] = useState(false);
  const [submitted, setSubmitted] = useState(undefined);

  const addSupervisorsMutation = useMutation(addContestSupervisorsMutationOptions(contest.jid));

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

  const getPermissionList = managementPermissions => {
    return !managementPermissions
      ? []
      : Object.keys(managementPermissions)
          .filter(p => managementPermissions[p])
          .map(p => SupervisorManagementPermission[p]);
  };

  const addSupervisors = async dataForm => {
    const usernames = dataForm.usernames
      .split('\n')
      .map(s => s.trim())
      .filter(s => s.length > 0);
    const data = {
      usernames,
      managementPermissions: getPermissionList(dataForm.managementPermissions),
    };
    const response = await addSupervisorsMutation.mutateAsync(data);
    if (Object.keys(response.alreadyAddedProfilesMap).length === 0 && response.unknownUsernames.length === 0) {
      toastActions.showSuccessToast('Supervisors added.');
      setIsDialogOpen(false);
    } else {
      setSubmitted(response);
    }
  };

  const renderDialogAddResultTable = () => {
    const { addedProfilesMap, alreadyAddedProfilesMap, unknownUsernames } = submitted;
    return (
      <>
        <div className={classNames(Classes.DIALOG_BODY, 'contest-user-dialog__result-body')}>
          <ContestSupervisorAddResultTable
            addedProfilesMap={addedProfilesMap}
            alreadyAddedProfilesMap={alreadyAddedProfilesMap}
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
      renderDialogAddResultTable()
    ) : (
      <ContestSupervisorAddForm renderFormComponents={renderDialogForm} onSubmit={addSupervisors} />
    );
  const dialogTitle = submitted !== undefined ? 'Add supervisors results' : 'Add supervisors';

  return (
    <>
      <Button small intent={Intent.PRIMARY} icon={<Plus />} onClick={toggleDialog} disabled={isDialogOpen}>
        Add supervisors
      </Button>
      <Dialog
        className="contest-supervisor-dialog"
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

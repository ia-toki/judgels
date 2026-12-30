import { Button, Callout, HTMLTable, Intent } from '@blueprintjs/core';
import { Flex } from '@blueprintjs/labs';
import { Field, Form } from 'react-final-form';

import { ActionButtons } from '../../../../../../components/ActionButtons/ActionButtons';
import { FormTableTextInput } from '../../../../../../components/forms/FormTableTextInput/FormTableTextInput';
import { FormUnsavedChangesAlert } from '../../../../../../components/forms/UnsavedChangesAlert/UnsavedChangesAlert';
import { ProblemSetterRole } from '../../../../../../modules/api/problem';
import { withSubmissionError } from '../../../../../../modules/form/submissionError';

const setterInputHelpers = {
  [ProblemSetterRole.Developer]: 'Comma-separated usernames. Fill only if different from writers.',
};

export default function ProblemSettersEditForm({ onSubmit, initialValues, setterFields, onCancel }) {
  return (
    <Form onSubmit={withSubmissionError(onSubmit)} initialValues={initialValues}>
      {({ handleSubmit, submitting, submitError }) => (
        <Flex asChild flexDirection="column" gap={2}>
          <form onSubmit={handleSubmit}>
            <FormUnsavedChangesAlert />
            {submitError && <Callout intent={Intent.DANGER}>{submitError}</Callout>}
            <HTMLTable striped>
              <tbody>
                {setterFields.map(({ role, title }) => (
                  <Field
                    key={role}
                    component={FormTableTextInput}
                    fixedKey
                    name={role}
                    label={title}
                    inputHelper={setterInputHelpers[role] || 'Comma-separated usernames.'}
                  />
                ))}
              </tbody>
            </HTMLTable>
            <ActionButtons justifyContent="end">
              <Button text="Cancel" disabled={submitting} onClick={onCancel} />
              <Button type="submit" text="Save" intent={Intent.PRIMARY} loading={submitting} />
            </ActionButtons>
          </form>
        </Flex>
      )}
    </Form>
  );
}

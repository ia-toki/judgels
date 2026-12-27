import { Button, HTMLTable, Intent } from '@blueprintjs/core';
import { Flex } from '@blueprintjs/labs';
import { Field, Form } from 'react-final-form';

import { ActionButtons } from '../../../../../components/ActionButtons/ActionButtons';
import { FormTableTextInput } from '../../../../../components/forms/FormTableTextInput/FormTableTextInput';
import { FormUnsavedChangesAlert } from '../../../../../components/forms/UnsavedChangesAlert/UnsavedChangesAlert';
import { Required, Slug, composeValidators } from '../../../../../components/forms/validations';
import { withSubmissionError } from '../../../../../modules/form/submissionError';

const slugField = {
  fixedKey: true,
  name: 'slug',
  label: 'Slug',
  validate: composeValidators(Required, Slug),
};

const nameField = {
  fixedKey: true,
  name: 'name',
  label: 'Name',
  validate: Required,
};

export default function ChapterGeneralEditForm({ onSubmit, initialValues, onCancel }) {
  return (
    <Form onSubmit={withSubmissionError(onSubmit)} initialValues={initialValues}>
      {({ handleSubmit, submitting }) => (
        <Flex asChild flexDirection="column" gap={2}>
          <form onSubmit={handleSubmit}>
            <FormUnsavedChangesAlert />
            <HTMLTable striped>
              <tbody>
                <Field component={FormTableTextInput} {...slugField} />
                <Field component={FormTableTextInput} {...nameField} />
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

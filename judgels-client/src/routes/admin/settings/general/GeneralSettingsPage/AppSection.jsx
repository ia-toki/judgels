import { Button, HTMLTable, Intent } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { Field, Form } from 'react-final-form';

import { ActionButtons } from '../../../../../components/ActionButtons/ActionButtons';
import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { HtmlText } from '../../../../../components/HtmlText/HtmlText';
import { FormRichTextArea } from '../../../../../components/forms/FormRichTextArea/FormRichTextArea';
import { FormTable } from '../../../../../components/forms/FormTable/FormTable';
import { FormTableTextInput } from '../../../../../components/forms/FormTableTextInput/FormTableTextInput';
import { FormUnsavedChangesAlert } from '../../../../../components/forms/UnsavedChangesAlert/UnsavedChangesAlert';
import { Required } from '../../../../../components/forms/validations';
import { updateSettingsMutationOptions } from '../../../../../modules/queries/setting';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function AppSection({ app }) {
  const updateSettingsMutation = useMutation(updateSettingsMutationOptions());

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const rows = [
    { key: 'name', title: 'Name', value: app.name },
    { key: 'slogan', title: 'Slogan', value: app.slogan },
    { key: 'announcement', title: 'Announcement', value: <HtmlText>{app.announcement || ''}</HtmlText> },
    { key: 'footer', title: 'Footer', value: <HtmlText>{app.footer || ''}</HtmlText> },
  ];

  const updateSettings = async values => {
    await updateSettingsMutation.mutateAsync(
      {
        app: {
          name: values.name,
          slogan: values.slogan || '',
          announcement: values.announcement || '',
          footer: values.footer || '',
        },
      },
      {
        onSuccess: () => toastActions.showSuccessToast('Settings updated.'),
      }
    );
    setIsEditing(false);
  };

  const renderEditButton = () => {
    return (
      !isEditing && (
        <Button small variant="outlined" icon={<Edit />} disabled={isEditDisabled} onClick={() => setIsEditing(true)}>
          Edit
        </Button>
      )
    );
  };

  const renderContent = () => {
    if (isEditing) {
      const initialValues = {
        name: app.name,
        slogan: app.slogan,
        announcement: app.announcement,
        footer: app.footer,
      };
      return (
        <Form onSubmit={updateSettings} initialValues={initialValues}>
          {({ handleSubmit, submitting }) => (
            <Flex asChild flexDirection="column" gap={2}>
              <form onSubmit={handleSubmit}>
                <FormUnsavedChangesAlert />
                <HTMLTable striped>
                  <tbody>
                    <Field component={FormTableTextInput} fixedKey name="name" label="Name" validate={Required} />
                    <Field component={FormTableTextInput} fixedKey name="slogan" label="Slogan" />
                  </tbody>
                </HTMLTable>
                <Field component={FormRichTextArea} rows={5} name="announcement" label="Announcement" />
                <Field component={FormRichTextArea} rows={2} name="footer" label="Footer" />
                <ActionButtons justifyContent="end">
                  <Button text="Cancel" disabled={submitting} onClick={() => setIsEditing(false)} />
                  <Button type="submit" text="Save" intent={Intent.PRIMARY} loading={submitting} />
                </ActionButtons>
              </form>
            </Flex>
          )}
        </Form>
      );
    }

    return <FormTable fixedKey rows={rows} />;
  };

  return (
    <div>
      <Flex asChild justifyContent="space-between" alignItems="center" gap={2}>
        <h4>
          <span>App</span>
          {renderEditButton()}
        </h4>
      </Flex>
      {renderContent()}
    </div>
  );
}

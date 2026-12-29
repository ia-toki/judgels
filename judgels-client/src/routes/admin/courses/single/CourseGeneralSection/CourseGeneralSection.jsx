import { Button } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { HtmlText } from '../../../../../components/HtmlText/HtmlText';
import { FormTable } from '../../../../../components/forms/FormTable/FormTable';
import { updateCourseMutationOptions } from '../../../../../modules/queries/course';
import CourseGeneralEditForm from '../CourseGeneralEditForm/CourseGeneralEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function CourseGeneralSection({ course }) {
  const updateCourseMutation = useMutation(updateCourseMutationOptions(course.jid, course.slug));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const rows = [
    { key: 'slug', title: 'Slug', value: course.slug },
    { key: 'name', title: 'Name', value: course.name },
    { key: 'description', title: 'Description', value: <HtmlText>{course.description || ''}</HtmlText> },
  ];

  const updateCourse = async data => {
    await updateCourseMutation.mutateAsync(
      { ...data, description: data.description || '' },
      {
        onSuccess: () => toastActions.showSuccessToast('Course updated.'),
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
        slug: course.slug || '',
        name: course.name || '',
        description: course.description || '',
      };
      return (
        <CourseGeneralEditForm
          initialValues={initialValues}
          onSubmit={updateCourse}
          onCancel={() => setIsEditing(false)}
        />
      );
    }
    return <FormTable fixedKey rows={rows} />;
  };

  return (
    <div>
      <Flex asChild justifyContent="space-between" alignItems="center" gap={2}>
        <h4>
          <span>General</span>
          {renderEditButton()}
        </h4>
      </Flex>
      {renderContent()}
    </div>
  );
}

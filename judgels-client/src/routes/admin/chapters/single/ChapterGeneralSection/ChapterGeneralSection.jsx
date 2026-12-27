import { Button } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from '@tanstack/react-router';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { FormTable } from '../../../../../components/forms/FormTable/FormTable';
import { updateChapterMutationOptions } from '../../../../../modules/queries/chapter';
import ChapterGeneralEditForm from '../ChapterGeneralEditForm/ChapterGeneralEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function ChapterGeneralSection({ chapter }) {
  const navigate = useNavigate();

  const updateChapterMutation = useMutation(updateChapterMutationOptions(chapter.jid));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const rows = [
    { key: 'jid', title: 'JID', value: chapter.jid },
    { key: 'slug', title: 'Slug', value: chapter.slug },
    { key: 'name', title: 'Name', value: chapter.name },
  ];

  const updateChapter = async data => {
    await updateChapterMutation.mutateAsync(data, {
      onSuccess: () => toastActions.showSuccessToast('Chapter updated.'),
    });
    setIsEditing(false);
    if (data.slug !== chapter.slug) {
      navigate({ to: `/admin/chapters/${data.slug}` });
    }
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
        slug: chapter.slug,
        name: chapter.name || '',
      };
      return (
        <ChapterGeneralEditForm
          initialValues={initialValues}
          onSubmit={updateChapter}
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

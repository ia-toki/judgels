import { Button } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { HtmlText } from '../../../../../components/HtmlText/HtmlText';
import { FormTable } from '../../../../../components/forms/FormTable/FormTable';
import { updateArchiveMutationOptions } from '../../../../../modules/queries/archive';
import ArchiveGeneralEditForm from '../ArchiveGeneralEditForm/ArchiveGeneralEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function ArchiveGeneralSection({ archive }) {
  const updateArchiveMutation = useMutation(updateArchiveMutationOptions(archive.jid));

  const [isEditing, setIsEditing] = useState(false);

  const rows = [
    { key: 'slug', title: 'Slug', value: archive.slug },
    { key: 'name', title: 'Name', value: archive.name },
    { key: 'category', title: 'Category', value: archive.category },
    { key: 'description', title: 'Description', value: <HtmlText>{archive.description || ''}</HtmlText> },
  ];

  const updateArchive = async data => {
    await updateArchiveMutation.mutateAsync(
      { ...data, description: data.description || '' },
      {
        onSuccess: () => toastActions.showSuccessToast('Archive updated.'),
      }
    );
    setIsEditing(false);
  };

  const renderEditButton = () => {
    return (
      !isEditing && (
        <Button small variant="outlined" icon={<Edit />} onClick={() => setIsEditing(true)}>
          Edit
        </Button>
      )
    );
  };

  const renderContent = () => {
    if (isEditing) {
      const initialValues = {
        slug: archive.slug || '',
        name: archive.name || '',
        category: archive.category || '',
        description: archive.description || '',
      };
      return (
        <ArchiveGeneralEditForm
          initialValues={initialValues}
          onSubmit={updateArchive}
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

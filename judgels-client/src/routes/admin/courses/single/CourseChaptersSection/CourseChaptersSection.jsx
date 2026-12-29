import { Button, HTMLTable } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation, useSuspenseQuery } from '@tanstack/react-query';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { parseAliasedLines, validateAliasedLines } from '../../../../../modules/form/aliasedLines';
import {
  courseChaptersQueryOptions,
  setCourseChaptersMutationOptions,
} from '../../../../../modules/queries/courseChapter';
import CourseChaptersEditForm from '../CourseChaptersEditForm/CourseChaptersEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function CourseChaptersSection({ course }) {
  const { data: chaptersResponse } = useSuspenseQuery(courseChaptersQueryOptions(course.jid));
  const setChaptersMutation = useMutation(setCourseChaptersMutationOptions(course.jid));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const updateChapters = async data => {
    const chapters = deserializeChapters(data.chapters);
    await setChaptersMutation.mutateAsync(chapters, {
      onSuccess: () => toastActions.showSuccessToast('Course chapters updated.'),
    });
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
      const initialValues = { chapters: serializeChapters(chaptersResponse.data, chaptersResponse.chaptersMap) };
      return (
        <CourseChaptersEditForm
          initialValues={initialValues}
          validator={validateChapters}
          onSubmit={updateChapters}
          onCancel={() => setIsEditing(false)}
        />
      );
    }
    const { data, chaptersMap } = chaptersResponse;
    const rows = data.map(courseChapter => (
      <tr key={courseChapter.chapterJid}>
        <td>{courseChapter.alias}</td>
        <td>{chaptersMap[courseChapter.chapterJid] && chaptersMap[courseChapter.chapterJid].name}</td>
      </tr>
    ));
    return (
      <HTMLTable striped className="table-list-condensed">
        <thead>
          <tr>
            <th className="col-narrow">Alias</th>
            <th>Name</th>
          </tr>
        </thead>
        <tbody>{rows}</tbody>
      </HTMLTable>
    );
  };

  return (
    <div>
      <Flex asChild justifyContent="space-between" alignItems="center" gap={2}>
        <h4>
          <span>Chapters</span>
          {renderEditButton()}
        </h4>
      </Flex>
      {renderContent()}
    </div>
  );
}

function serializeChapters(chapters, chaptersMap) {
  return chapters.map(c => `${c.alias},${chaptersMap[c.chapterJid].slug}`).join('\n');
}

function deserializeChapters(chapters) {
  return parseAliasedLines(chapters).map(({ elements: s }) => ({
    alias: s[0],
    slug: s[1],
  }));
}

function validateChapters(value) {
  return validateAliasedLines(value, {});
}

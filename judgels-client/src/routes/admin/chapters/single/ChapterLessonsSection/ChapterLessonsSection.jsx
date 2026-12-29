import { Button, HTMLTable } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation, useSuspenseQuery } from '@tanstack/react-query';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { parseAliasedLines, validateAliasedLines } from '../../../../../modules/form/aliasedLines';
import {
  chapterLessonsQueryOptions,
  setChapterLessonsMutationOptions,
} from '../../../../../modules/queries/chapterLesson';
import ChapterLessonsEditForm from '../ChapterLessonsEditForm/ChapterLessonsEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function ChapterLessonsSection({ chapter }) {
  const { data: response } = useSuspenseQuery(chapterLessonsQueryOptions(chapter.jid));
  const setLessonsMutation = useMutation(setChapterLessonsMutationOptions(chapter.jid));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const updateLessons = async data => {
    const lessons = deserializeLessons(data.lessons);
    await setLessonsMutation.mutateAsync(lessons, {
      onSuccess: () => toastActions.showSuccessToast('Chapter lessons updated.'),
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
      const initialValues = { lessons: serializeLessons(response.data, response.lessonsMap) };
      return (
        <ChapterLessonsEditForm
          initialValues={initialValues}
          validator={validateLessons}
          onSubmit={updateLessons}
          onCancel={() => setIsEditing(false)}
        />
      );
    }
    const { data, lessonsMap } = response;
    const rows = data.map(lesson => (
      <tr key={lesson.lessonJid}>
        <td>{lesson.alias}</td>
        <td>{lessonsMap[lesson.lessonJid] && lessonsMap[lesson.lessonJid].slug}</td>
      </tr>
    ));
    return (
      <HTMLTable striped className="table-list-condensed">
        <thead>
          <tr>
            <th className="col-narrow">Alias</th>
            <th>Slug</th>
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
          <span>Lessons</span>
          {renderEditButton()}
        </h4>
      </Flex>
      {renderContent()}
    </div>
  );
}

function serializeLessons(lessons, lessonsMap) {
  return lessons.map(c => `${c.alias},${lessonsMap[c.lessonJid].slug}`).join('\n');
}

function deserializeLessons(lessons) {
  return parseAliasedLines(lessons).map(({ elements: s }) => ({
    alias: s[0],
    slug: s[1],
  }));
}

function validateLessons(value) {
  return validateAliasedLines(value, {});
}

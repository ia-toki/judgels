import { Button, HTMLTable } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation, useSuspenseQuery } from '@tanstack/react-query';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { ProblemType } from '../../../../../modules/api/problem';
import { parseAliasedLines, validateAliasedLines } from '../../../../../modules/form/aliasedLines';
import {
  chapterProblemsQueryOptions,
  setChapterProblemsMutationOptions,
} from '../../../../../modules/queries/chapterProblem';
import ChapterProblemsEditForm from '../ChapterProblemsEditForm/ChapterProblemsEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function ChapterProblemsSection({ chapter }) {
  const { data: response } = useSuspenseQuery(chapterProblemsQueryOptions(chapter.jid));
  const setProblemsMutation = useMutation(setChapterProblemsMutationOptions(chapter.jid));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const updateProblems = async data => {
    const problems = deserializeProblems(data.problems);
    await setProblemsMutation.mutateAsync(problems, {
      onSuccess: () => toastActions.showSuccessToast('Chapter problems updated.'),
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
      const initialValues = { problems: serializeProblems(response.data, response.problemsMap) };
      return (
        <ChapterProblemsEditForm
          initialValues={initialValues}
          validator={validateProblems}
          onSubmit={updateProblems}
          onCancel={() => setIsEditing(false)}
        />
      );
    }
    const { data, problemsMap } = response;
    const rows = data.map(problem => (
      <tr key={problem.problemJid}>
        <td>{problem.alias}</td>
        <td>{problemsMap[problem.problemJid] && problemsMap[problem.problemJid].slug}</td>
        <td>{problem.type}</td>
      </tr>
    ));
    return (
      <HTMLTable striped className="table-list-condensed">
        <thead>
          <tr>
            <th className="col-narrow">Alias</th>
            <th>Slug</th>
            <th className="col-medium">Type</th>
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
          <span>Problems</span>
          {renderEditButton()}
        </h4>
      </Flex>
      {renderContent()}
    </div>
  );
}

function serializeProblems(problems, problemsMap) {
  // The type comes from the problem itself, so that saving corrects a wrong type that is already saved.
  return problems
    .map(p => {
      const { slug, type } = problemsMap[p.problemJid];
      if (type !== ProblemType.Programming) {
        return `${p.alias},${slug},${type}`;
      } else {
        return `${p.alias},${slug}`;
      }
    })
    .join('\n');
}

function deserializeProblems(problems) {
  return parseAliasedLines(problems).map(({ elements: s }) => ({
    alias: s[0],
    slug: s[1],
    type: s[2] || undefined,
  }));
}

function validateProblems(value) {
  return validateAliasedLines(value, { maxElements: 3, validateElements: validateType });
}

function validateType([, , type]) {
  const types = Object.values(ProblemType);
  return !type || types.includes(type) ? undefined : `Type must be either ${types.join(' or ')}`;
}

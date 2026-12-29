import { Button, HTMLTable } from '@blueprintjs/core';
import { Edit } from '@blueprintjs/icons';
import { Flex } from '@blueprintjs/labs';
import { useMutation, useSuspenseQuery } from '@tanstack/react-query';

import { useEditableSection } from '../../../../../components/EditableSections/EditableSections';
import { ProblemType } from '../../../../../modules/api/problem';
import { parseAliasedLines, validateAliasedLines } from '../../../../../modules/form/aliasedLines';
import {
  problemSetProblemsQueryOptions,
  setProblemSetProblemsMutationOptions,
} from '../../../../../modules/queries/problemSetProblem';
import ProblemSetProblemsEditForm from '../ProblemSetProblemsEditForm/ProblemSetProblemsEditForm';

import * as toastActions from '../../../../../modules/toast/toastActions';

export function ProblemSetProblemsSection({ problemSet }) {
  const { data: response } = useSuspenseQuery(problemSetProblemsQueryOptions(problemSet.jid));
  const setProblemsMutation = useMutation(setProblemSetProblemsMutationOptions(problemSet.jid));

  const { isEditing, isEditDisabled, setIsEditing } = useEditableSection();

  const updateProblems = async data => {
    const problems = deserializeProblems(data.problems);
    await setProblemsMutation.mutateAsync(problems, {
      onSuccess: () => toastActions.showSuccessToast('Problemset problems updated.'),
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
      const initialValues = {
        problems: serializeProblems(response.data, response.problemsMap, response.contestsMap),
      };
      return (
        <ProblemSetProblemsEditForm
          initialValues={initialValues}
          validator={validateProblems}
          onSubmit={updateProblems}
          onCancel={() => setIsEditing(false)}
        />
      );
    }
    const { data, problemsMap, contestsMap } = response;
    const rows = data.map(problem => (
      <tr key={problem.problemJid}>
        <td>{problem.alias}</td>
        <td>{problemsMap[problem.problemJid] && problemsMap[problem.problemJid].slug}</td>
        <td>
          {problem.contestJids
            .map(jid => contestsMap[jid])
            .filter(c => c)
            .map(c => c.slug)
            .join(';')}
        </td>
      </tr>
    ));
    return (
      <HTMLTable striped className="table-list-condensed">
        <thead>
          <tr>
            <th className="col-narrow">Alias</th>
            <th>Slug</th>
            <th>Contest</th>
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

function serializeProblems(problems, problemsMap, contestsMap) {
  // The type comes from the problem itself, so that saving corrects a wrong type that is already saved.
  return problems
    .map(p => {
      const { slug, type } = problemsMap[p.problemJid];
      if (p.contestJids.length > 0) {
        const contestSlugs = p.contestJids
          .map(jid => contestsMap[jid])
          .filter(c => c)
          .map(c => c.slug)
          .join(';');
        return `${p.alias},${slug},${type},${contestSlugs}`;
      } else if (type !== ProblemType.Programming) {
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
    contestSlugs: (s[3] || '')
      .split(';')
      .filter(slug => slug)
      .map(slug => slug.trim()),
  }));
}

function validateProblems(value) {
  return validateAliasedLines(value, { maxElements: 4, validateElements: validateType });
}

function validateType([, , type]) {
  const types = Object.values(ProblemType);
  return !type || types.includes(type) ? undefined : `Type must be either ${types.join(' or ')}`;
}

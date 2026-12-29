import { act, render, screen, within } from '@testing-library/react';

import { TestRouter } from '../../../../../test/RouterWrapper';
import { ContestContestantRemoveResultTable } from './ContestContestantRemoveResultTable';

describe('ContestContestantRemoveResultTable', () => {
  const renderComponent = async ({
    removedProfilesMap = {
      budi: { username: 'budi' },
      andi: { username: 'andi' },
    },
    notMemberUsernames = ['dudi', 'caca'],
    unknownUsernames = ['zoro'],
  } = {}) => {
    await act(async () =>
      render(
        <TestRouter>
          <ContestContestantRemoveResultTable
            removedProfilesMap={removedProfilesMap}
            notMemberUsernames={notMemberUsernames}
            unknownUsernames={unknownUsernames}
          />
        </TestRouter>
      )
    );
  };

  test('renders the correct tables', async () => {
    await renderComponent();

    const tables = screen.getAllByRole('table');

    const removedContestantRows = within(tables[0]).getAllByRole('row');
    expect(removedContestantRows).toHaveLength(2);
    expect(removedContestantRows[0]).toHaveTextContent('andi');
    expect(removedContestantRows[1]).toHaveTextContent('budi');

    const notMemberRows = within(tables[1]).getAllByRole('row');
    expect(notMemberRows).toHaveLength(2);
    expect(notMemberRows[0]).toHaveTextContent('caca');
    expect(notMemberRows[1]).toHaveTextContent('dudi');

    const unknownContestantRows = within(tables[2]).getAllByRole('row');
    expect(unknownContestantRows).toHaveLength(1);
    expect(unknownContestantRows[0]).toHaveTextContent('zoro');
  });
});

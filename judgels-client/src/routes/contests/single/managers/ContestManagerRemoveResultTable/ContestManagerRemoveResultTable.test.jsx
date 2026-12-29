import { act, render, screen, within } from '@testing-library/react';

import { TestRouter } from '../../../../../test/RouterWrapper';
import { ContestManagerRemoveResultTable } from './ContestManagerRemoveResultTable';

describe('ContestManagerRemoveResultTable', () => {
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
          <ContestManagerRemoveResultTable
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

    const removedManagerRows = within(tables[0]).getAllByRole('row');
    expect(removedManagerRows).toHaveLength(2);
    expect(removedManagerRows[0]).toHaveTextContent('andi');
    expect(removedManagerRows[1]).toHaveTextContent('budi');

    const notMemberRows = within(tables[1]).getAllByRole('row');
    expect(notMemberRows).toHaveLength(2);
    expect(notMemberRows[0]).toHaveTextContent('caca');
    expect(notMemberRows[1]).toHaveTextContent('dudi');

    const unknownManagerRows = within(tables[2]).getAllByRole('row');
    expect(unknownManagerRows).toHaveLength(1);
    expect(unknownManagerRows[0]).toHaveTextContent('zoro');
  });
});

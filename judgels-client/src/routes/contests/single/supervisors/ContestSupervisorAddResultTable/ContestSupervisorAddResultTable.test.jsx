import { act, render, screen, within } from '@testing-library/react';

import { TestRouter } from '../../../../../test/RouterWrapper';
import { ContestSupervisorAddResultTable } from './ContestSupervisorAddResultTable';

describe('ContestSupervisorAddResultTable', () => {
  const renderComponent = async ({
    addedProfilesMap = {
      budi: { username: 'budi' },
      andi: { username: 'andi' },
    },
    alreadyAddedProfilesMap = {
      caca: { username: 'caca' },
      dudi: { username: 'dudi' },
    },
    unknownUsernames = ['zoro'],
  } = {}) => {
    await act(async () =>
      render(
        <TestRouter>
          <ContestSupervisorAddResultTable
            addedProfilesMap={addedProfilesMap}
            alreadyAddedProfilesMap={alreadyAddedProfilesMap}
            unknownUsernames={unknownUsernames}
          />
        </TestRouter>
      )
    );
  };

  test('renders the correct tables', async () => {
    await renderComponent();

    const tables = screen.getAllByRole('table');

    const addedSupervisorRows = within(tables[0]).getAllByRole('row');
    expect(addedSupervisorRows).toHaveLength(2);
    expect(addedSupervisorRows[0].textContent).toEqual('andi');
    expect(addedSupervisorRows[1].textContent).toEqual('budi');

    const alreadySupervisorRows = within(tables[1]).getAllByRole('row');
    expect(alreadySupervisorRows).toHaveLength(2);
    expect(alreadySupervisorRows[0].textContent).toEqual('caca');
    expect(alreadySupervisorRows[1].textContent).toEqual('dudi');

    const unknownSupervisorRows = within(tables[2]).getAllByRole('row');
    expect(unknownSupervisorRows).toHaveLength(1);
    expect(unknownSupervisorRows[0].textContent).toEqual('zoro');
  });
});

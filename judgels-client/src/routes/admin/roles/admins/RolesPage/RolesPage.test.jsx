import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { userWebConfigQueryOptions } from '../../../../../modules/queries/userWeb';
import { queryClient } from '../../../../../modules/queryClient';
import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import RolesPage from './RolesPage';

describe('RolesPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid1' });
  });

  afterEach(() => {
    queryClient.clear();
  });

  const renderComponent = async () => {
    queryClient.setQueryData(userWebConfigQueryOptions().queryKey, { trainingEnabled: true });
    nockApi()
      .get('/v2/user-web/config')
      .reply(200, { roles: ['SYSTEM_ADMIN', 'TRAINING_ADMIN'], trainingEnabled: true });
    nockApi()
      .get('/v2/user-roles')
      .query({ role: ['SYSTEM_ADMIN', 'PROBLEM_ADMIN', 'CONTEST_ADMIN', 'TRAINING_ADMIN'] })
      .reply(200, {
        data: {
          page: [
            { userJid: 'userJid2', roles: ['PROBLEM_ADMIN', 'PROBLEM_WRITER'] },
            { userJid: 'userJid1', roles: ['SYSTEM_ADMIN', 'TRAINING_ADMIN'] },
          ],
          totalCount: 2,
        },
        profilesMap: {
          userJid1: { username: 'andi' },
          userJid2: { username: 'budi' },
        },
      })
      .persist();

    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={['/admin/roles/admins']}>
            <RolesPage />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
  };

  const rowOf = async username => (await screen.findByRole('link', { name: username })).closest('tr');

  const renderRoles = row =>
    within(row)
      .queryAllByRole('cell')
      .slice(1, -1)
      .map(cell => cell.textContent);

  test('renders the roles table in the order given', async () => {
    await renderComponent();
    await rowOf('andi');

    const rows = screen.getAllByRole('row').slice(1);
    expect(rows.map(row => within(row).getAllByRole('link')[0].textContent)).toEqual(['budi', 'andi']);
    expect(rows.map(renderRoles)).toEqual([
      ['', 'ADMIN', '', ''],
      ['ADMIN', '', '', 'ADMIN'],
    ]);
    expect(screen.getByText('Showing 1..2 of 2 results')).toBeInTheDocument();
  });

  test('locks removing the own roles', async () => {
    await renderComponent();
    expect(within(await rowOf('andi')).getByRole('button', { name: /remove/i })).toBeDisabled();
  });

  test('edits a user in a dialog', async () => {
    await renderComponent();
    const user = userEvent.setup();

    await user.click(within(await rowOf('budi')).getByRole('button', { name: /edit/i }));
    expect(await screen.findByText('Edit roles of budi')).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: /problem admin/i })).toBeChecked();
  });

  test('removes a user, keeping the problem writer role', async () => {
    await renderComponent();
    const user = userEvent.setup();

    await user.click(within(await rowOf('budi')).getByRole('button', { name: /remove/i }));
    expect(screen.getByText('Remove all admin roles from budi?')).toBeInTheDocument();

    const scope = nockApi().put('/v2/user-roles/userJid2', ['PROBLEM_WRITER']).reply(200);
    await user.click(screen.getByRole('button', { name: /^remove$/i }));
    await waitFor(() => expect(scope.isDone()).toBe(true));
  });

  test('opens the add dialog', async () => {
    await renderComponent();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: /add admins/i }));
    expect(await screen.findByLabelText(/usernames/i)).toBeInTheDocument();
  });
});

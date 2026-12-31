import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../test/RouterWrapper';
import { nockApi } from '../../../../utils/nock';
import ProblemWritersPage from './ProblemWritersPage';

describe('ProblemWritersPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const defaultUsers = [
    { userJid: 'JIDUSER2', roles: ['CONTEST_ADMIN', 'PROBLEM_WRITER'] },
    { userJid: 'JIDUSER1', roles: ['PROBLEM_WRITER'] },
  ];

  const renderComponent = async ({ users = defaultUsers } = {}) => {
    nockApi()
      .get('/v2/user-roles')
      .query({ role: 'PROBLEM_WRITER' })
      .reply(200, {
        data: { page: users, totalCount: users.length },
        profilesMap: {
          JIDUSER1: { username: 'andi' },
          JIDUSER2: { username: 'budi' },
        },
      })
      .persist();

    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={['/admin/problem-writers']} path="/admin/problem-writers">
            <ProblemWritersPage />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );

    await screen.findByRole('button', { name: /add problem writers/i });
  };

  test('writers, in the order given', async () => {
    await renderComponent();

    const rows = within(await screen.findByRole('table'))
      .getAllByRole('row')
      .slice(1);
    expect(rows.map(row => within(row).getAllByRole('cell')[0].textContent)).toEqual(['budi', 'andi']);
    expect(screen.getByText('Showing 1..2 of 2 results')).toBeInTheDocument();
  });

  test('no writers', async () => {
    await renderComponent({ users: [] });
    await screen.findByText('No writers.');

    expect(screen.getByText('No writers.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  test('searches writers by username', async () => {
    await renderComponent();
    const user = userEvent.setup();

    const scope = nockApi()
      .get('/v2/user-roles')
      .query({ role: 'PROBLEM_WRITER', term: 'bud' })
      .reply(200, {
        data: { page: [defaultUsers[0]], totalCount: 1 },
        profilesMap: { JIDUSER2: { username: 'budi' } },
      });
    await user.type(screen.getByRole('textbox'), 'bud');
    await user.keyboard('{Enter}');

    await waitFor(() => expect(scope.isDone()).toBe(true));
    await waitFor(() =>
      expect(
        within(screen.getByRole('table'))
          .getAllByRole('row')
          .slice(1)
          .map(row => row.textContent)
      ).toEqual(['budi'])
    );
  });

  test('removes a writer', async () => {
    await renderComponent();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Remove budi' }));
    expect(screen.getByText('Remove budi from problem writers?')).toBeInTheDocument();

    const scope = nockApi()
      .post('/v2/user-roles/remove', { usernames: ['budi'], roles: ['PROBLEM_WRITER'] })
      .reply(200, {});
    await user.click(screen.getByRole('button', { name: /^remove$/i }));
    await waitFor(() => expect(scope.isDone()).toBe(true));
  });
});

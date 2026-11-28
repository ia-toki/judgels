import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import ProblemWritersPage from './ProblemWritersPage';

describe('ProblemWritersPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const defaultUsers = [
    { userJid: 'JIDUSER2', roles: ['CONTEST_ADMIN', 'PROBLEM_WRITER'] },
    { userJid: 'JIDUSER1', roles: ['PROBLEM_WRITER'] },
  ];

  const renderComponent = async ({ roles = ['PROBLEM_ADMIN'], users = defaultUsers } = {}) => {
    nockApi().get('/v2/user-web/config').reply(200, { roles });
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
          <TestRouter initialEntries={['/admin/roles/problem-writers']} path="/admin/roles/problem-writers">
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

  test('shows both tabs to a user who is also a system admin', async () => {
    await renderComponent({ roles: ['SYSTEM_ADMIN', 'PROBLEM_ADMIN'] });

    expect(screen.getByRole('link', { name: 'Admins' })).toHaveAttribute('href', '/admin/roles/admins');
    expect(screen.getByRole('link', { name: 'Problem Writers' })).toHaveAttribute(
      'href',
      '/admin/roles/problem-writers'
    );
  });

  test('shows no tabs to a problem admin only', async () => {
    await renderComponent();

    expect(screen.queryByRole('link', { name: 'Admins' })).not.toBeInTheDocument();
  });

  test('shows only the add problem writers button to a problem admin only', async () => {
    await renderComponent();

    expect(screen.getByRole('button', { name: /add problem writers/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /add admins/i })).not.toBeInTheDocument();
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

  test('removes a writer, keeping their other roles', async () => {
    await renderComponent();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Remove budi' }));
    expect(screen.getByText('Remove budi from problem writers?')).toBeInTheDocument();

    const scope = nockApi().put('/v2/user-roles/JIDUSER2', ['CONTEST_ADMIN']).reply(200);
    await user.click(screen.getByRole('button', { name: /^remove$/i }));
    await waitFor(() => expect(scope.isDone()).toBe(true));
  });
});

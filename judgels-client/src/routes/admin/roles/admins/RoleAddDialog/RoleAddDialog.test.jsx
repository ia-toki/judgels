import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import { RoleAddDialog } from './RoleAddDialog';

describe('RoleAddDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid1' });
  });

  const openDialog = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <RoleAddDialog />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /add admins/i }));
    return user;
  };

  test('adds admins, keeping the users not found', async () => {
    const user = await openDialog();

    await user.type(await screen.findByLabelText(/usernames/i), 'caca\ndodi');
    expect(screen.getByRole('button', { name: /^submit$/i })).toBeDisabled();
    await user.click(screen.getByRole('checkbox', { name: /contest admin/i }));

    const scope = nockApi()
      .post('/v2/user-roles/add', { usernames: ['caca', 'dodi'], roles: ['CONTEST_ADMIN'] })
      .reply(200, {
        addedProfilesMap: { caca: { username: 'caca' } },
        alreadyAddedProfilesMap: {},
        unknownUsernames: ['dodi'],
      });
    await user.click(screen.getByRole('button', { name: /^submit$/i }));
    await waitFor(() => expect(scope.isDone()).toBe(true));

    expect(await screen.findByText('Users not found: dodi')).toBeInTheDocument();
    expect(screen.getByLabelText(/usernames/i)).toHaveValue('dodi');
  });

  test('closes after adding every user', async () => {
    const user = await openDialog();

    await user.type(await screen.findByLabelText(/usernames/i), 'caca');
    await user.click(screen.getByRole('checkbox', { name: /contest admin/i }));

    nockApi()
      .post('/v2/user-roles/add', { usernames: ['caca'], roles: ['CONTEST_ADMIN'] })
      .reply(200, {
        addedProfilesMap: { caca: { username: 'caca' } },
        alreadyAddedProfilesMap: {},
        unknownUsernames: [],
      });
    await user.click(screen.getByRole('button', { name: /^submit$/i }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });
});

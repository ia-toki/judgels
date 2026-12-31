import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../test/RouterWrapper';
import { nockApi } from '../../../../utils/nock';
import { RoleEditDialog } from './RoleEditDialog';

describe('RoleEditDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid1' });
  });

  const renderComponent = async (user, onClose = () => {}) => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <RoleEditDialog user={user} onClose={onClose} />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
  };

  test('locks the own system admin role', async () => {
    await renderComponent({ userJid: 'userJid1', username: 'andi', roles: ['SYSTEM_ADMIN'], isSelf: true });
    expect(await screen.findByRole('checkbox', { name: /system admin/i })).toBeDisabled();
  });

  test('adds and removes only the changed roles', async () => {
    const onClose = vi.fn();
    await renderComponent(
      { userJid: 'userJid2', username: 'budi', roles: ['PROBLEM_ADMIN', 'PROBLEM_WRITER'], isSelf: false },
      onClose
    );
    const user = userEvent.setup();

    expect(await screen.findByRole('checkbox', { name: /problem admin/i })).toBeChecked();
    expect(screen.getByRole('button', { name: /save/i })).toBeDisabled();
    await user.click(screen.getByRole('checkbox', { name: /problem admin/i }));
    await user.click(screen.getByRole('checkbox', { name: /contest admin/i }));

    const scope = nockApi()
      .post('/v2/user-roles/add', { usernames: ['budi'], roles: ['CONTEST_ADMIN'] })
      .reply(200, {})
      .post('/v2/user-roles/remove', { usernames: ['budi'], roles: ['PROBLEM_ADMIN'] })
      .reply(200, {});
    await user.click(screen.getByRole('button', { name: /save/i }));
    await waitFor(() => expect(scope.isDone()).toBe(true));
    await waitFor(() => expect(onClose).toHaveBeenCalled());
  });
});

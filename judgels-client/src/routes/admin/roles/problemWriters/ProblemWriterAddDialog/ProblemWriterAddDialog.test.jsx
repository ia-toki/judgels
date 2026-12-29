import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import { ProblemWriterAddDialog } from './ProblemWriterAddDialog';

describe('ProblemWriterAddDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const openDialog = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <ProblemWriterAddDialog />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /add problem writers/i }));
    return user;
  };

  test('adds writers, keeping the users not found', async () => {
    const user = await openDialog();

    await user.type(await screen.findByLabelText(/usernames/i), 'caca\n\n dodi \ncaca');

    const scope = nockApi()
      .post('/v2/user-roles/add', { usernames: ['caca', 'dodi'], roles: ['PROBLEM_WRITER'] })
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

    nockApi()
      .post('/v2/user-roles/add', { usernames: ['caca'], roles: ['PROBLEM_WRITER'] })
      .reply(200, {
        addedProfilesMap: { caca: { username: 'caca' } },
        alreadyAddedProfilesMap: {},
        unknownUsernames: [],
      });
    await user.click(screen.getByRole('button', { name: /^submit$/i }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });
});

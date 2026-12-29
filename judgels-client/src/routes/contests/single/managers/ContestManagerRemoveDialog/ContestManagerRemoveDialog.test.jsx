import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import { ContestManagerRemoveDialog } from './ContestManagerRemoveDialog';

describe('ContestManagerRemoveDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <ContestManagerRemoveDialog contest={{ jid: 'contestJid' }} />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
  };

  test('form', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const button = screen.getByRole('button');
    await user.click(button);

    const usernames = screen.getByRole('textbox');
    await user.type(usernames, 'andi\n\nbudi\n caca  \n');

    nockApi()
      .post('/v2/contests/contestJid/managers/remove', { usernames: ['andi', 'budi', 'caca'] })
      .reply(200, {
        removedProfilesMap: { andi: { username: 'andi' } },
        notMemberUsernames: ['budi'],
        unknownUsernames: ['caca'],
      });

    const submitButton = screen.getByRole('button', { name: /remove$/i });
    await user.click(submitButton);

    await waitFor(() => expect(nock.isDone()).toBe(true));

    expect(await screen.findByText('Removed managers (1)')).toBeInTheDocument();
    expect(await screen.findByText('Not managers (1)')).toBeInTheDocument();
    expect(await screen.findByText('Users not found (1)')).toBeInTheDocument();
  });
});

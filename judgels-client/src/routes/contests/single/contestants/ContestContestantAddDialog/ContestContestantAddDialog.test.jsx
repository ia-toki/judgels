import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import { ContestContestantAddDialog } from './ContestContestantAddDialog';

describe('ContestContestantAddDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <ContestContestantAddDialog contest={{ jid: 'contestJid' }} />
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
      .post('/v2/contests/contestJid/contestants/add', { usernames: ['andi', 'budi', 'caca'] })
      .reply(200, {
        addedProfilesMap: { andi: { username: 'andi' } },
        alreadyAddedProfilesMap: { budi: { username: 'budi' } },
        unknownUsernames: ['caca'],
      });

    const submitButton = screen.getByRole('button', { name: /add$/i });
    await user.click(submitButton);

    await waitFor(() => expect(nock.isDone()).toBe(true));

    expect(await screen.findByText('Added contestants (1)')).toBeInTheDocument();
    expect(await screen.findByText('Already contestants (1)')).toBeInTheDocument();
    expect(await screen.findByText('Users not found (1)')).toBeInTheDocument();
  });
});

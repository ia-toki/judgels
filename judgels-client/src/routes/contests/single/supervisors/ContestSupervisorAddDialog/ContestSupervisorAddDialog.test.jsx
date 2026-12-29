import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import { ContestSupervisorAddDialog } from './ContestSupervisorAddDialog';

describe('ContestSupervisorAddDialog', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter>
            <ContestSupervisorAddDialog contest={{ jid: 'contestJid' }} />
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

    const announcementPermission = screen.getByRole('checkbox', { name: /announcements/i });
    await user.click(announcementPermission);

    const clarificationPermission = screen.getByRole('checkbox', { name: /clarifications/i });
    await user.click(clarificationPermission);

    nockApi()
      .post('/v2/contests/contestJid/supervisors/add', {
        usernames: ['andi', 'budi', 'caca'],
        managementPermissions: ['ANNOUNCEMENT', 'CLARIFICATION'],
      })
      .reply(200, {
        addedProfilesMap: { andi: { username: 'andi' } },
        alreadyAddedProfilesMap: { budi: { username: 'budi' } },
        unknownUsernames: ['caca'],
      });

    const dialog = screen.getByRole('dialog');
    const submitButton = within(dialog).getByRole('button', { name: /^add$/i });
    await user.click(submitButton);

    await waitFor(() => expect(nock.isDone()).toBe(true));

    expect(await screen.findByText('Added supervisors (1)')).toBeInTheDocument();
    expect(await screen.findByText('Already supervisors, permissions updated (1)')).toBeInTheDocument();
    expect(await screen.findByText('Users not found (1)')).toBeInTheDocument();
  });
});

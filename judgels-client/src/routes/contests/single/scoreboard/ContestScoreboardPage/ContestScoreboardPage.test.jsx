import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { ContestStyle } from '../../../../../modules/api/contest';
import { ContestScoreboardType } from '../../../../../modules/api/contestScoreboard';
import { IcpcScoreboardProblemState } from '../../../../../modules/api/scoreboard';
import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import ContestScoreboardPage from './ContestScoreboardPage';

describe('ContestScoreboardPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const mockScoreboard = {
    data: {
      type: ContestScoreboardType.Official,
      scoreboard: {
        state: {
          contestantJids: [],
          problemJids: [],
          problemAliases: [],
        },
        content: {
          entries: [],
        },
      },
      totalEntries: 0,
      updatedTime: 0,
    },
    profilesMap: {},
    config: { canViewOfficialAndFrozen: false, canViewClosedProblems: false, canRefresh: true, pageSize: 0 },
  };

  const renderComponent = async ({ scoreboard: sb } = {}) => {
    nockApi().get('/v2/contests/slug/contest-slug').reply(200, {
      jid: 'contestJid',
      slug: 'contest-slug',
      style: ContestStyle.ICPC,
    });

    nockApi()
      .get('/v2/contests/contestJid/scoreboard')
      .query({ frozen: false, showClosedProblems: false })
      .reply(200, sb);

    await act(async () => {
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={['/contests/contest-slug/scoreboard']} path="/contests/$contestSlug/scoreboard">
            <ContestScoreboardPage />
          </TestRouter>
        </QueryClientProviderWrapper>
      );
    });
  };

  test('renders placeholder when there is no scoreboard', async () => {
    await renderComponent();
    expect(await screen.findByText(/no scoreboard/i)).toBeInTheDocument();
  });

  test('renders scoreboard without frozen notice for official scoreboard', async () => {
    await renderComponent({ scoreboard: mockScoreboard });
    expect(await screen.findByRole('table')).toBeInTheDocument();
    expect(screen.queryByText(/FROZEN/)).not.toBeInTheDocument();
  });

  test('renders scoreboard with frozen notice for frozen scoreboard', async () => {
    await renderComponent({
      scoreboard: {
        ...mockScoreboard,
        data: {
          ...mockScoreboard.data,
          type: ContestScoreboardType.Frozen,
        },
      },
    });
    expect(await screen.findByRole('table')).toBeInTheDocument();
    expect(screen.getByText(/FROZEN/)).toBeInTheDocument();
  });

  test('opens the submissions of a contestant for a problem', async () => {
    await renderComponent({
      scoreboard: {
        ...mockScoreboard,
        data: {
          ...mockScoreboard.data,
          scoreboard: {
            state: { contestantJids: ['JIDUSER1'], problemJids: ['JIDPROG1'], problemAliases: ['A'] },
            content: {
              entries: [
                {
                  rank: 1,
                  contestantJid: 'JIDUSER1',
                  totalAccepted: 1,
                  totalPenalties: 3,
                  attemptsList: [1],
                  penaltyList: [3],
                  problemStateList: [IcpcScoreboardProblemState.Accepted],
                },
              ],
            },
          },
          totalEntries: 1,
        },
        profilesMap: { JIDUSER1: { username: 'andi' } },
        config: { ...mockScoreboard.config, canViewSubmissions: true },
      },
    });

    const getSubmissions = nockApi()
      .get('/v2/contests/submissions/programming/user-problem')
      .query({ contestJid: 'contestJid', username: 'andi', problemAlias: 'A' })
      .reply(200, { data: [] });

    await screen.findByRole('table');
    await userEvent.setup().click(document.querySelector('td.clickable'));

    expect(await screen.findByText('Submissions by andi for problem A')).toBeInTheDocument();
    await waitFor(() => expect(getSubmissions.isDone()).toBe(true));
  });
});

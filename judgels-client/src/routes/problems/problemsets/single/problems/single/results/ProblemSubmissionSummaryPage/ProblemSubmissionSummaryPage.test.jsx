import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

import { setSession } from '../../../../../../../../modules/session';
import { WebPrefsProvider } from '../../../../../../../../modules/webPrefs';
import { QueryClientProviderWrapper } from '../../../../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../../../../utils/nock';
import ProblemSubmissionSummaryPage from './ProblemSubmissionSummaryPage';

describe('ProblemSubmissionSummaryPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'JIDUSER1' });
  });

  test('regrades the answers of the user shown', async () => {
    nockApi().get('/v2/problemsets/slug/set-1').reply(200, { jid: 'JIDPRSE1', slug: 'set-1' });
    nockApi().get('/v2/problemsets/JIDPRSE1/problems/B').reply(200, { alias: 'B', problemJid: 'JIDBUND1' });
    nockApi()
      .persist()
      .get('/v4/training/submissions/bundle/summary')
      .query({ containerJid: 'JIDPRSE1', username: 'andi', problemAlias: 'B', language: 'id' })
      .reply(200, {
        profile: { username: 'andi' },
        config: { canManage: true, userJids: ['JIDUSER2'], problemJids: ['JIDBUND1'] },
        itemJidsByProblemJid: { JIDBUND1: ['JIDITEM1'] },
        submissionsByItemJid: {},
        itemTypesMap: { JIDITEM1: 'SHORT_ANSWER' },
        problemAliasesMap: {},
        problemNamesMap: { JIDBUND1: 'Quiz' },
      });

    await act(async () =>
      render(
        <WebPrefsProvider>
          <QueryClientProviderWrapper>
            <TestRouter
              initialEntries={['/problems/set-1/B/results/users/andi']}
              path="/problems/$problemSetSlug/$problemAlias/results/users/$username"
            >
              <ProblemSubmissionSummaryPage />
            </TestRouter>
          </QueryClientProviderWrapper>
        </WebPrefsProvider>
      )
    );

    expect(await screen.findByText(/Quiz/)).toBeInTheDocument();

    const regrade = nockApi()
      .post('/v4/training/submissions/bundle/regrade')
      .query({ containerJid: 'JIDPRSE1', username: 'andi', problemAlias: 'B' })
      .reply(200);

    await userEvent.setup().click(screen.getByRole('button', { name: /regrade/i }));

    await waitFor(() => expect(regrade.isDone()).toBe(true));
  });
});

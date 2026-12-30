import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import ChapterCreatePage from './ChapterCreatePage';

describe('ChapterCreatePage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async () => {
    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={['/admin/chapters/-/new']}>
            <ChapterCreatePage />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );

    return userEvent.setup();
  };

  test('creates a chapter', async () => {
    const user = await renderComponent();

    await user.type(screen.getByRole('textbox', { name: /slug/i }), 'new-chapter');

    const name = screen.getByRole('textbox', { name: /name/i });
    await user.type(name, 'New Chapter');

    nockApi()
      .post('/v2/chapters', { slug: 'new-chapter', name: 'New Chapter' })
      .reply(200, { jid: 'chapterJid', slug: 'new-chapter', name: 'New Chapter' });

    const submitButton = screen.getByRole('button', { name: /create/i });
    await user.click(submitButton);

    await waitFor(() => expect(nock.isDone()).toBe(true));
  });

  test('shows an error when the slug already exists', async () => {
    const user = await renderComponent();

    await user.type(screen.getByRole('textbox', { name: /slug/i }), 'old-chapter');
    await user.type(screen.getByRole('textbox', { name: /name/i }), 'Old Chapter');

    nockApi()
      .post('/v2/chapters')
      .reply(400, { type: 'ChapterSlugAlreadyExists', message: 'Chapter slug already exists.' });

    await user.click(screen.getByRole('button', { name: /create/i }));

    expect(await screen.findByText(/slug already exists/i)).toBeInTheDocument();
  });
});

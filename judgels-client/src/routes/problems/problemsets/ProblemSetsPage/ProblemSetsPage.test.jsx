import { act, render, screen, waitFor } from '@testing-library/react';
import nock from 'nock';

import { setSession } from '../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../test/RouterWrapper';
import { nockApi } from '../../../../utils/nock';
import ProblemSetsPage from './ProblemSetsPage';

describe('ProblemSetsPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async (response, initialEntries = ['/'], query = true) => {
    nockApi().get('/v2/problemsets').query(query).reply(200, response);

    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={initialEntries}>
            <ProblemSetsPage />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
  };

  test('renders problemsets', async () => {
    await renderComponent({
      data: {
        page: [
          {
            jid: 'JIDPS1',
            slug: 'ps-1',
            name: 'Problemset One',
            archiveJid: 'JIDARC1',
            description: '<p>Problemset text</p>',
          },
        ],
        totalCount: 1,
      },
      archiveDescriptionsMap: { JIDARC1: '<p>Archive text</p>' },
      problemSetProgressesMap: {},
      profilesMap: {},
    });

    expect(await screen.findByText('Problemset One')).toBeInTheDocument();
    expect(screen.getByText(/most recently added problemsets/i)).toBeInTheDocument();

    const archiveDescription = screen.getByText('Archive text');
    const problemSetDescription = screen.getByText('Problemset text');
    expect(archiveDescription.closest('.content-row__meta')).not.toContainElement(problemSetDescription);
    expect(archiveDescription.compareDocumentPosition(problemSetDescription)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
  });

  test('renders archive filter banner', async () => {
    await renderComponent(
      {
        data: {
          page: [{ jid: 'JIDPS1', slug: 'ps-1', name: 'Problemset One', archiveJid: 'JIDARC1', description: '' }],
          totalCount: 1,
        },
        archiveName: 'Archive One',
        archiveDescriptionsMap: {},
        problemSetProgressesMap: {},
        profilesMap: {},
      },
      ['/problemsets?archive=archive-1']
    );

    expect(await screen.findByText('Problemset One')).toBeInTheDocument();
    expect(screen.getByText(/problemsets in archive/i)).toBeInTheDocument();
    expect(screen.getByText('Archive One')).toBeInTheDocument();
  });

  test('renders search results banner', async () => {
    await renderComponent(
      {
        data: {
          page: [{ jid: 'JIDPS1', slug: 'ps-1', name: 'Problemset One', archiveJid: 'JIDARC1', description: '' }],
          totalCount: 1,
        },
        archiveName: 'Archive One',
        archiveDescriptionsMap: {},
        problemSetProgressesMap: {},
        profilesMap: {},
      },
      ['/problemsets?term=foo&archive=archive-1'],
      { archiveSlug: 'archive-1', term: 'foo' }
    );

    expect(await screen.findByText('Problemset One')).toBeInTheDocument();
    expect(screen.getByText(/search results for:/i)).toBeInTheDocument();
    expect(screen.getByText('foo')).toBeInTheDocument();
  });

  test('renders empty placeholder', async () => {
    await renderComponent({
      data: { page: [], totalCount: 0 },
      archiveDescriptionsMap: {},
      problemSetProgressesMap: {},
      profilesMap: {},
    });

    await waitFor(() => expect(screen.getByText(/no problemsets/i)).toBeInTheDocument());
  });
});

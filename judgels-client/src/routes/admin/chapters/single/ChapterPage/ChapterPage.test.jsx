import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import nock from 'nock';

import { setSession } from '../../../../../modules/session';
import { QueryClientProviderWrapper } from '../../../../../test/QueryClientProviderWrapper';
import { TestRouter } from '../../../../../test/RouterWrapper';
import { nockApi } from '../../../../../utils/nock';
import ChapterPage from './ChapterPage';

describe('ChapterPage', () => {
  beforeEach(() => {
    setSession('token', { jid: 'userJid' });
  });

  const renderComponent = async () => {
    nockApi()
      .get('/v2/chapters')
      .reply(200, {
        data: [
          {
            id: 1,
            jid: 'JIDCHAPTER1',
            slug: 'chapter-1',
            name: 'Chapter 1',
          },
        ],
      });

    nockApi()
      .get('/v2/chapters/JIDCHAPTER1/lessons')
      .reply(200, {
        data: [{ alias: 'A', lessonJid: 'JIDLESSON1' }],
        lessonsMap: { JIDLESSON1: { slug: 'lesson-1' } },
      });

    nockApi()
      .get('/v2/chapters/JIDCHAPTER1/problems')
      .reply(200, {
        data: [{ alias: 'A', problemJid: 'JIDPROBLEM1', type: 'PROGRAMMING' }],
        problemsMap: { JIDPROBLEM1: { slug: 'problem-1', type: 'PROGRAMMING' } },
      });

    await act(async () =>
      render(
        <QueryClientProviderWrapper>
          <TestRouter initialEntries={['/admin/chapters/chapter-1']} path="/admin/chapters/$chapterSlug">
            <ChapterPage />
          </TestRouter>
        </QueryClientProviderWrapper>
      )
    );
  };

  test('details', async () => {
    await renderComponent();

    await screen.findAllByText(/Chapter 1/);

    const tables = screen.getAllByRole('table');

    expect(
      within(tables[0])
        .getAllByRole('row')
        .map(row =>
          within(row)
            .getAllByRole('cell')
            .map(cell => cell.textContent)
        )
    ).toEqual([
      ['JID', 'JIDCHAPTER1'],
      ['Slug', 'chapter-1'],
      ['Name', 'Chapter 1'],
    ]);

    expect(
      within(tables[1])
        .getAllByRole('row')
        .slice(1)
        .map(row =>
          within(row)
            .getAllByRole('cell')
            .map(cell => cell.textContent)
        )
    ).toEqual([['A', 'lesson-1']]);

    expect(
      within(tables[2])
        .getAllByRole('row')
        .slice(1)
        .map(row =>
          within(row)
            .getAllByRole('cell')
            .map(cell => cell.textContent)
        )
    ).toEqual([['A', 'problem-1', 'PROGRAMMING']]);
  });

  test('general form', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[0]);

    const slug = screen.getByRole('textbox', { name: /slug/i });
    expect(slug).toHaveValue('chapter-1');
    await user.clear(slug);
    await user.type(slug, 'new-chapter');

    const name = screen.getByRole('textbox', { name: /name/i });
    expect(name).toHaveValue('Chapter 1');
    await user.clear(name);
    await user.type(name, 'New Chapter');

    nockApi().post('/v2/chapters/JIDCHAPTER1', { slug: 'new-chapter', name: 'New Chapter' }).reply(200);

    await user.click(screen.getByRole('button', { name: /save/i }));

    await waitFor(() => expect(nock.isDone()).toBe(true));
  });

  test('general form shows an error when the slug already exists', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[0]);

    const slug = screen.getByRole('textbox', { name: /slug/i });
    await user.clear(slug);
    await user.type(slug, 'old-chapter');

    nockApi()
      .post('/v2/chapters/JIDCHAPTER1')
      .reply(400, { type: 'ChapterSlugAlreadyExists', message: 'Chapter slug already exists.' });

    await user.click(screen.getByRole('button', { name: /save/i }));

    expect(await screen.findByText(/slug already exists/i)).toBeInTheDocument();
  });

  test('lessons form', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[1]);

    const lessons = document.querySelector('textarea[name="lessons"]');
    expect(lessons).toHaveValue('A,lesson-1');
    await user.clear(lessons);
    await user.type(lessons, 'A,intro');

    nockApi()
      .put('/v2/chapters/JIDCHAPTER1/lessons', [{ alias: 'A', slug: 'intro' }])
      .reply(200);

    await user.click(screen.getByRole('button', { name: /save/i }));

    await waitFor(() => expect(nock.isDone()).toBe(true));
  });

  test('problems form', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[2]);

    const problems = document.querySelector('textarea[name="problems"]');
    expect(problems).toHaveValue('A,problem-1');
    await user.clear(problems);
    await user.type(problems, 'A,new-problem');

    nockApi()
      .put('/v2/chapters/JIDCHAPTER1/problems', [{ alias: 'A', slug: 'new-problem' }])
      .reply(200);

    await user.click(screen.getByRole('button', { name: /save/i }));

    await waitFor(() => expect(nock.isDone()).toBe(true));
  });

  test('lessons form shows the unknown lessons', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[1]);

    const lessons = document.querySelector('textarea[name="lessons"]');
    await user.clear(lessons);
    await user.type(lessons, 'A,bogus-1{enter}B,bogus-2');

    nockApi().put('/v2/chapters/JIDCHAPTER1/lessons').reply(400, {
      type: 'ChapterLessonSlugsNotAllowed',
      message: 'Lessons not found or not allowed: bogus-1, bogus-2',
    });

    await user.click(screen.getByRole('button', { name: /save/i }));

    expect(await screen.findByText('Lessons not found or not allowed: bogus-1, bogus-2')).toBeInTheDocument();
    expect(lessons).toHaveValue('A,bogus-1{enter}B,bogus-2'.replace('{enter}', '\n'));
  });

  test('problems form shows the unknown problems', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[2]);

    const problems = document.querySelector('textarea[name="problems"]');
    await user.clear(problems);
    await user.type(problems, 'A,bogus-1{enter}B,bogus-2');

    nockApi().put('/v2/chapters/JIDCHAPTER1/problems').reply(400, {
      type: 'ChapterProblemSlugsNotAllowed',
      message: 'Problems not found or not allowed: bogus-1, bogus-2',
    });

    await user.click(screen.getByRole('button', { name: /save/i }));

    expect(await screen.findByText('Problems not found or not allowed: bogus-1, bogus-2')).toBeInTheDocument();
    expect(problems).toHaveValue('A,bogus-1{enter}B,bogus-2'.replace('{enter}', '\n'));
  });

  test('problems form shows the problems with a wrong type', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[2]);

    const problems = document.querySelector('textarea[name="problems"]');
    await user.clear(problems);
    await user.type(problems, 'A,bogus-1{enter}B,bogus-2');

    nockApi()
      .put('/v2/chapters/JIDCHAPTER1/problems')
      .reply(400, { type: 'ProblemTypesMismatched', message: 'Wrong type for problems: bogus-1, bogus-2' });

    await user.click(screen.getByRole('button', { name: /save/i }));

    expect(await screen.findByText('Wrong type for problems: bogus-1, bogus-2')).toBeInTheDocument();
    expect(problems).toHaveValue('A,bogus-1{enter}B,bogus-2'.replace('{enter}', '\n'));
  });

  test('problems form shows the problems in another chapter', async () => {
    await renderComponent();

    const user = userEvent.setup();

    const editButtons = await screen.findAllByRole('button', { name: /edit/i });
    await user.click(editButtons[2]);

    const problems = document.querySelector('textarea[name="problems"]');
    await user.clear(problems);
    await user.type(problems, 'A,bogus-1{enter}B,bogus-2');

    nockApi().put('/v2/chapters/JIDCHAPTER1/problems').reply(400, {
      type: 'ChapterProblemSlugsAlreadyUsed',
      message: 'Problems already in another chapter: bogus-1, bogus-2',
    });

    await user.click(screen.getByRole('button', { name: /save/i }));

    expect(await screen.findByText('Problems already in another chapter: bogus-1, bogus-2')).toBeInTheDocument();
    expect(problems).toHaveValue('A,bogus-1{enter}B,bogus-2'.replace('{enter}', '\n'));
  });
});

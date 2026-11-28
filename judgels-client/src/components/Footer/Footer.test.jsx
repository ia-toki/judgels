import { render, screen } from '@testing-library/react';

import { userWebConfigQueryOptions } from '../../modules/queries/userWeb';
import { queryClient } from '../../modules/queryClient';
import { Footer } from './Footer';

describe('Footer', () => {
  afterEach(() => {
    queryClient.clear();
  });

  test('shows the app footer after Powered by Judgels', () => {
    queryClient.setQueryData(userWebConfigQueryOptions().queryKey, {
      appFooter: '<a href="https://example.com/privacy">Privacy Policy</a>',
    });

    render(<Footer />);

    expect(screen.getByRole('link', { name: 'Judgels' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Privacy Policy' })).toHaveAttribute('href', 'https://example.com/privacy');
  });

  test('shows only Powered by Judgels when there is no app footer', () => {
    queryClient.setQueryData(userWebConfigQueryOptions().queryKey, {});

    render(<Footer />);

    expect(screen.getByRole('link', { name: 'Judgels' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Privacy Policy' })).not.toBeInTheDocument();
  });
});

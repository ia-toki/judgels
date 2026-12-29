import { Flex } from '@blueprintjs/labs';
import { useQuery } from '@tanstack/react-query';
import { useLocation } from '@tanstack/react-router';

import { ContentCard } from '../../../../components/ContentCard/ContentCard';
import { ContentList } from '../../../../components/ContentList/ContentList';
import { LoadingContentRow } from '../../../../components/ContentRow/LoadingContentRow';
import Pagination from '../../../../components/Pagination/Pagination';
import SearchBox from '../../../../components/SearchBox/SearchBox';
import { problemSetsQueryOptions } from '../../../../modules/queries/problemSet';
import { ProblemSetCard } from '../ProblemSetCard/ProblemSetCard';

const PAGE_SIZE = 20;

export default function ProblemSetsPage() {
  const location = useLocation();

  const archiveSlug = location.search.archive;
  const term = location.search.term;
  const page = location.search.page;

  const { data: response, isFetching } = useQuery(problemSetsQueryOptions({ archiveSlug, term, page }));

  const renderHeader = () => {
    return (
      <Flex flexDirection="column" gap={2}>
        <Flex justifyContent="end">{renderFilter()}</Flex>
        <div>{renderFilterResultsBanner()}</div>
      </Flex>
    );
  };

  const renderFilterResultsBanner = () => {
    if (!archiveSlug && !term) {
      return <>Most recently added problemsets:</>;
    }

    const archiveName = response && response.archiveName;

    if (archiveName && !term) {
      return (
        <>
          Problemsets in archive <b>{archiveName}</b>:
        </>
      );
    }
    if (!term) {
      return null;
    }

    const archiveNameResult = archiveName ? (
      <>
        {' '}
        in archive <b>{archiveName}:</b>
      </>
    ) : (
      ''
    );

    return (
      <>
        Search results for: <b>{term}</b>
        {archiveNameResult}
      </>
    );
  };

  const renderFilter = () => {
    return <SearchBox onRouteChange={searchBoxUpdateQueries} initialValue={term || ''} isLoading={isFetching} />;
  };

  const renderProblemSets = () => {
    if (!response) {
      return <LoadingContentRow />;
    }

    const { data, archiveDescriptionsMap, problemSetProgressesMap, profilesMap } = response;
    if (!data) {
      return <LoadingContentRow />;
    }

    if (data.page.length === 0) {
      return (
        <p>
          <small>No problemsets.</small>
        </p>
      );
    }
    return (
      <ContentList>
        {data.page.map(problemSet => (
          <ProblemSetCard
            key={problemSet.jid}
            problemSet={problemSet}
            archiveDescription={archiveDescriptionsMap[problemSet.archiveJid]}
            progress={problemSetProgressesMap[problemSet.jid]}
            profilesMap={profilesMap}
          />
        ))}
      </ContentList>
    );
  };

  const searchBoxUpdateQueries = (term, queries) => {
    return { ...queries, page: undefined, term };
  };

  return (
    <ContentCard title="Browse problemsets">
      <Flex flexDirection="column" gap={4}>
        {renderHeader()}
        {renderProblemSets()}
        {response && <Pagination pageSize={PAGE_SIZE} totalCount={response.data.totalCount} />}
      </Flex>
    </ContentCard>
  );
}

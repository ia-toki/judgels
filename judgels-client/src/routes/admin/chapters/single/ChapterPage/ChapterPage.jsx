import { Flex } from '@blueprintjs/labs';
import { useSuspenseQuery } from '@tanstack/react-query';
import { useParams } from '@tanstack/react-router';

import { BreadcrumbTitle } from '../../../../../components/BreadcrumbTitle/BreadcrumbTitle';
import { ContentCard } from '../../../../../components/ContentCard/ContentCard';
import { EditableSections } from '../../../../../components/EditableSections/EditableSections';
import { chapterBySlugQueryOptions } from '../../../../../modules/queries/chapter';
import { ChapterGeneralSection } from '../ChapterGeneralSection/ChapterGeneralSection';
import { ChapterLessonsSection } from '../ChapterLessonsSection/ChapterLessonsSection';
import { ChapterProblemsSection } from '../ChapterProblemsSection/ChapterProblemsSection';

export default function ChapterPage() {
  const { chapterSlug } = useParams({ strict: false });

  const { data: chapter } = useSuspenseQuery(chapterBySlugQueryOptions(chapterSlug));

  // The chapter leaves the list under its old slug shortly before the page moves to its new slug.
  if (!chapter) {
    return null;
  }

  return (
    <ContentCard
      title={<BreadcrumbTitle items={[{ text: 'Chapters', to: '/admin/chapters' }, { text: chapter.slug }]} />}
    >
      <EditableSections>
        <Flex flexDirection="column" gap={8}>
          <ChapterGeneralSection chapter={chapter} />
          <ChapterLessonsSection chapter={chapter} />
          <ChapterProblemsSection chapter={chapter} />
        </Flex>
      </EditableSections>
    </ContentCard>
  );
}

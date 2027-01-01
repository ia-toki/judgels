import type {ReactNode} from 'react';
import Link from '@docusaurus/Link';
import Heading from '@theme/Heading';
import Layout from '@theme/Layout';
import Illustration from '@site/src/components/Illustration';
import styles from './index.module.css';

const FEATURES: {title: string; description: string}[] = [
  {
    title: 'Various problem types',
    description:
      'Batch, interactive, output-only, and functional (IOI 2010+) problem types, with and without subtasks. Supports multilanguage problem statements.',
  },
  {
    title: 'Rich contest features',
    description:
      'IOI- and ICPC-style contests. Supports virtual contests, where contestants can start at different times. Various user roles, such as contest managers and supervisors.',
  },
  {
    title: 'Easy to deploy',
    description:
      'Packaged as Docker images. Can be easily deployed using our Ansible playbooks.',
  },
];

function Hero() {
  return (
    <header className={styles.hero}>
      <div>
        <Heading as="h1" className={styles.title}>
          Run your own programming contest
        </Heading>
        <p className={styles.text}>
          An open-source platform for IOI- and ICPC-style programming contests,
          used by <Link to="https://tlx.toki.id">TLX</Link> and the Indonesian
          National Olympiad in Informatics.
        </p>
        <div className={styles.actions}>
          <Link
            className="button button--primary button--lg"
            to="/docs/introduction">
            Read the docs
          </Link>
          <Link
            className="button button--outline button--primary button--lg"
            to="/docs/deployment/installation">
            Install
          </Link>
        </div>
      </div>
      <Illustration className={styles.illustration} />
    </header>
  );
}

function Features() {
  return (
    <ul className={styles.features}>
      {FEATURES.map(({title, description}) => (
        <li key={title}>
          <Heading as="h2" className={styles.featureTitle}>
            {title}
          </Heading>
          <p>{description}</p>
        </li>
      ))}
    </ul>
  );
}

export default function Home(): ReactNode {
  return (
    <Layout
      title="Programming contest platform"
      description="An open-source platform for IOI- and ICPC-style programming contests.">
      <Hero />
      <main>
        <Features />
      </main>
    </Layout>
  );
}

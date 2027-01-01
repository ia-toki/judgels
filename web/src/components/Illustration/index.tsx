import clsx from 'clsx';
import styles from './styles.module.css';

// The lines of code in the solution, as indentations and widths.
const CODE = [
  {indent: 0, width: 58},
  {indent: 12, width: 66},
  {indent: 12, width: 44},
  {indent: 0, width: 14},
];

function Solution() {
  return (
    <g transform="translate(2 2)">
      <path
        className={styles.box}
        d="M6 0H94L120 26V130a6 6 0 0 1 -6 6H6a6 6 0 0 1 -6 -6V6a6 6 0 0 1 6 -6z"
      />
      <path className={styles.line} d="M94 0V26H120" />
      <text className={styles.label} x={60} y={50} textAnchor="middle">
        solution.cpp
      </text>
      {CODE.map(({indent, width}, i) => (
        <rect
          key={i}
          className={styles.codeLine}
          x={14 + indent}
          y={68 + i * 14}
          width={width}
          height={6}
          rx={2}
        />
      ))}
    </g>
  );
}

function Verdict() {
  return (
    <g transform="translate(262 48)">
      <rect className={styles.box} width={140} height={44} rx={6} />
      <text className={styles.code} x={16} y={27}>
        Accepted
      </text>
      <g transform="translate(102 8.5)">
        <rect
          className={styles.keySide}
          x={0.7}
          y={0.7}
          width={26.6}
          height={25.6}
          rx={1.5}
        />
        <rect
          className={styles.keyTop}
          x={2.3}
          y={1.5}
          width={23.4}
          height={21.8}
          rx={1.1}
        />
        <path className={styles.tick} d="M8.5 12.8l4 4l7.5 -8" />
      </g>
    </g>
  );
}

// A solution sent to the cloud, with the verdict it gets.
export default function Illustration({className}: {className?: string}) {
  return (
    <svg
      className={clsx(styles.illustration, className)}
      viewBox="0 0 404 140"
      role="img"
      aria-label="A solution is sent to Judgels, and gets an Accepted verdict">
      <path className={styles.cable} d="M122 70H262" />
      <path
        className={styles.box}
        transform="translate(191 72)"
        d="M-18 18H19.5A12 12 0 0 0 22.5 -5.6A15 15 0 0 0 -4.5 -15A9.8 9.8 0 0 0 -21.2 -5.6A12 12 0 0 0 -18 18z"
      />
      <Solution />
      <Verdict />
    </svg>
  );
}

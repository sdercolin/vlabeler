import React from 'react';
import styles from './styles.module.css';

type Props = {
  src: string;
  alt: string;
  // Badge positions in percent of the image size, numbered from 1 in order.
  points: [number, number][];
};

export default function AnnotatedImage({src, alt, points}: Props): React.JSX.Element {
  return (
    <figure className={styles.figure}>
      <img src={src} alt={alt} className={styles.image} />
      {points.map(([x, y], i) => (
        <span key={i} className={styles.badge} style={{left: `${x}%`, top: `${y}%`}} aria-hidden>
          {i + 1}
        </span>
      ))}
    </figure>
  );
}

import React, {useRef, useState} from 'react';
import clsx from 'clsx';
import {translate} from '@docusaurus/Translate';
import envelope from './envelope.json';
import styles from './styles.module.css';

// `a さ` from the C4 folder of 紅月やなぎ 連続音Full v1: _ささすぃさすせさ.wav=a さC4,1353.74,550,-752.71,400,200
const SAMPLE = '_ささすぃさすせさ.wav';
const ALIAS = 'a さC4';
const RANGE_START = 1200;
const RANGE_END = 2250;
const INITIAL = {left: 1353.74, ovl: 1553.74, preu: 1753.74, fixed: 1903.74, right: 2106.45};

const W = 840;
const WAVE_TOP = 28;
const WAVE_H = 170;
const LANE_TOP = WAVE_TOP + WAVE_H + 40;
const LANE_H = 26;
const H = LANE_TOP + LANE_H * 2 + 46;

type Key = keyof typeof INITIAL;
type Points = Record<Key, number>;

const ORDER: Key[] = ['left', 'ovl', 'preu', 'fixed', 'right'];

const x = (ms: number) => ((ms - RANGE_START) / (RANGE_END - RANGE_START)) * W;
const ms = (px: number) => RANGE_START + (px / W) * (RANGE_END - RANGE_START);
const fmt = (v: number) => String(Math.round(v * 100) / 100);

function clamp(points: Points, key: Key, value: number): Points {
  const p = {...points, [key]: Math.min(Math.max(value, RANGE_START), RANGE_END)};
  switch (key) {
    case 'left':
      p.left = Math.min(p.left, p.preu);
      break;
    case 'preu':
      p.preu = Math.min(Math.max(p.preu, p.left), p.fixed);
      break;
    case 'fixed':
      p.fixed = Math.min(Math.max(p.fixed, p.preu, p.ovl), p.right);
      break;
    case 'ovl':
      p.ovl = Math.min(p.ovl, p.fixed);
      break;
    case 'right':
      p.right = Math.max(p.right, p.fixed);
      break;
  }
  return p;
}

// Dragging the primary parameter (preutterance by default) moves every line together, like in the editor.
function movePrimary(points: Points, value: number): Points {
  const lo = RANGE_START - Math.min(points.left, points.ovl);
  const hi = RANGE_END - points.right;
  const delta = Math.min(Math.max(value - points.preu, lo), hi);
  return Object.fromEntries(ORDER.map((k) => [k, points[k] + delta])) as Points;
}

export default function OtoParameters(): React.JSX.Element {
  const [points, setPoints] = useState<Points>(INITIAL);
  const [active, setActive] = useState<Key | null>(null);
  const drag = useRef<{key: Key; alone: boolean} | null>(null);
  const svg = useRef<SVGSVGElement>(null);

  const labels: Record<Key, {name: string; short: string; help: string}> = {
    left: {
      name: translate({id: 'oto.left.name', message: 'Offset'}),
      short: translate({id: 'oto.left.short', message: 'Left'}),
      help: translate({
        id: 'oto.left.help',
        message: 'Where the sound starts to be used. Everything to its left is ignored.',
      }),
    },
    ovl: {
      name: translate({id: 'oto.ovl.name', message: 'Overlap'}),
      short: translate({id: 'oto.ovl.short', message: 'Ovl'}),
      help: translate({
        id: 'oto.ovl.help',
        message:
          'The previous note fades out until this point, crossfading into this sound. Can be left of the offset (negative value) to leave a gap.',
      }),
    },
    preu: {
      name: translate({id: 'oto.preu.name', message: 'Preutterance'}),
      short: translate({id: 'oto.preu.short', message: 'Preu'}),
      help: translate({
        id: 'oto.preu.help',
        message:
          'The point placed exactly on the note start, usually the vowel onset. Everything before it is sung ahead of the beat. Dragging it moves all lines together; hold Shift to move it alone.',
      }),
    },
    fixed: {
      name: translate({id: 'oto.fixed.name', message: 'Fixed'}),
      short: translate({id: 'oto.fixed.short', message: 'Fixed'}),
      help: translate({
        id: 'oto.fixed.help',
        message: 'The part from the offset up to here is never stretched, so the consonant keeps its natural length.',
      }),
    },
    right: {
      name: translate({id: 'oto.right.name', message: 'Cutoff'}),
      short: translate({id: 'oto.right.short', message: 'Cutoff'}),
      help: translate({
        id: 'oto.right.help',
        message:
          'Where the sound stops being used. The part between fixed and cutoff is stretched to fill the note length. Written as a negative value: the length measured from the offset.',
      }),
    },
  };

  const values: Record<Key, number> = {
    left: points.left,
    ovl: points.ovl - points.left,
    preu: points.preu - points.left,
    fixed: points.fixed - points.left,
    right: -(points.right - points.left),
  };

  const toMs = (clientX: number) => {
    const rect = svg.current!.getBoundingClientRect();
    return ms(((clientX - rect.left) / rect.width) * W);
  };

  const update = (key: Key, value: number, alone: boolean) =>
    setPoints((p) => (key === 'preu' && !alone ? movePrimary(p, value) : clamp(p, key, value)));

  const onPointerDown = (key: Key) => (e: React.PointerEvent) => {
    (e.target as Element).setPointerCapture(e.pointerId);
    drag.current = {key, alone: e.shiftKey};
    setActive(key);
  };
  const onPointerMove = (e: React.PointerEvent) => {
    if (drag.current) update(drag.current.key, toMs(e.clientX), drag.current.alone);
  };
  const onPointerUp = () => {
    drag.current = null;
  };
  const onKeyDown = (key: Key) => (e: React.KeyboardEvent) => {
    const step = e.key === 'ArrowLeft' ? -5 : e.key === 'ArrowRight' ? 5 : 0;
    if (!step) return;
    e.preventDefault();
    update(key, points[key] + step, e.shiftKey);
  };

  const mid = WAVE_TOP + WAVE_H / 2;
  const bw = W / envelope.length;
  const fadeStart = Math.min(points.left, points.ovl);
  const noteY = LANE_TOP + LANE_H + 8;

  return (
    <figure className={styles.figure}>
      <svg
        ref={svg}
        viewBox={`0 0 ${W} ${H}`}
        className={styles.svg}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerUp}
        role="group"
        aria-label={translate({id: 'oto.figure.label', message: 'Interactive oto parameter editor'})}>
        <rect x={0} y={WAVE_TOP} width={W} height={WAVE_H} className={styles.canvas} />
        {envelope.map((v, i) => (
          <rect
            key={i}
            x={i * bw}
            y={mid - (v * WAVE_H) / 2}
            width={bw + 0.5}
            height={Math.max(1, v * WAVE_H)}
            className={styles.wave}
          />
        ))}
        <rect x={0} y={WAVE_TOP} width={x(points.left)} height={WAVE_H} className={styles.ignored} />
        <rect x={x(points.right)} y={WAVE_TOP} width={W - x(points.right)} height={WAVE_H} className={styles.ignored} />
        <rect
          x={x(points.left)}
          y={mid}
          width={x(points.fixed) - x(points.left)}
          height={WAVE_H / 2}
          className={styles.fixedFill}
        />

        {ORDER.map((key) => (
          <g
            key={key}
            className={clsx(styles.line, styles[key], active === key && styles.active)}
            tabIndex={0}
            role="slider"
            aria-label={labels[key].name}
            aria-valuenow={Math.round(values[key])}
            onPointerDown={onPointerDown(key)}
            onKeyDown={onKeyDown(key)}
            onFocus={() => setActive(key)}>
            <line x1={x(points[key])} x2={x(points[key])} y1={WAVE_TOP} y2={WAVE_TOP + WAVE_H} />
            <rect x={x(points[key]) - 8} y={WAVE_TOP} width={16} height={WAVE_H} className={styles.hit} />
            <text x={x(points[key])} y={WAVE_TOP - 8} textAnchor="middle">
              {labels[key].short}
            </text>
          </g>
        ))}

        <text x={0} y={LANE_TOP - 10} className={styles.caption}>
          {translate({id: 'oto.lane.caption', message: 'How UTAU uses it when this note follows another one:'})}
        </text>
        <rect x={0} y={LANE_TOP} width={x(fadeStart)} height={LANE_H} className={styles.prevNote} />
        <polygon
          points={`${x(fadeStart)},${LANE_TOP} ${x(points.ovl)},${LANE_TOP + LANE_H} ${x(fadeStart)},${LANE_TOP + LANE_H}`}
          className={styles.prevNote}
        />
        <text x={6} y={LANE_TOP + 18} className={styles.laneText}>
          {translate({id: 'oto.lane.previous', message: 'previous note'})}
        </text>
        <rect
          x={x(points.left)}
          y={noteY}
          width={x(points.fixed) - x(points.left)}
          height={LANE_H}
          className={styles.asRecorded}
        />
        <rect
          x={x(points.fixed)}
          y={noteY}
          width={x(points.right) - x(points.fixed)}
          height={LANE_H}
          className={styles.stretched}
        />
        <text x={x(points.left) + 6} y={noteY + 18} className={styles.laneText}>
          {translate({id: 'oto.lane.asRecorded', message: 'as recorded'})}
        </text>
        <text x={x(points.fixed) + 6} y={noteY + 18} className={styles.laneText}>
          {translate({id: 'oto.lane.stretched', message: 'stretched'})}
        </text>
        <line x1={x(points.preu)} x2={x(points.preu)} y1={LANE_TOP - 4} y2={H - 14} className={styles.beat} />
        <text x={x(points.preu)} y={H - 2} textAnchor="middle" className={styles.caption}>
          {translate({id: 'oto.lane.beat', message: 'note starts here'})}
        </text>
      </svg>

      <pre className={styles.oto}>
        {SAMPLE}={ALIAS},
        {(['left', 'fixed', 'right', 'preu', 'ovl'] as Key[]).map((key, i) => (
          <span key={key}>
            {i > 0 && ','}
            <span className={clsx(styles.value, styles[key], active === key && styles.active)}>{fmt(values[key])}</span>
          </span>
        ))}
      </pre>

      <dl className={styles.legend}>
        {ORDER.map((key) => (
          <div
            key={key}
            className={clsx(styles.item, active === key && styles.activeItem)}
            onMouseEnter={() => setActive(key)}>
            <dt className={clsx(styles.value, styles[key])}>{labels[key].name}</dt>
            <dd>{labels[key].help}</dd>
          </div>
        ))}
      </dl>

      <button type="button" className="button button--sm button--secondary" onClick={() => setPoints(INITIAL)}>
        {translate({id: 'oto.reset', message: 'Reset'})}
      </button>
    </figure>
  );
}

const SLOTS = 6;

/** Chart series colour: `--viz-N` (index.css), by a fixed slot so a colour always means the same thing. */
export const vizColor = (slot: number) => `var(--viz-${(((slot % SLOTS) + SLOTS) % SLOTS) + 1})`;

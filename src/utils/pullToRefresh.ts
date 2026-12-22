export const PULL_TRIGGER_PX = 96;
export const PULL_MAX_VISUAL_PX = 136;
const PULL_RESISTANCE = 0.52;

export function shouldBeginPull(params: {
  canScrollUp: boolean;
  touchCount: number;
  dx: number;
  dy: number;
  touchSlop?: number;
}): boolean {
  const slop = params.touchSlop ?? 10;
  if (params.canScrollUp || params.touchCount !== 1) return false;
  return params.dy > slop * 2 && params.dy > Math.abs(params.dx) * 1.6;
}

export function computeDampedPullOffset(
  rawDy: number,
  triggerPx: number = PULL_TRIGGER_PX,
  maxPx: number = PULL_MAX_VISUAL_PX,
): number {
  if (rawDy <= 0 || maxPx <= 0) return 0;
  const linear = rawDy * PULL_RESISTANCE;
  if (linear <= triggerPx) return linear;
  const extra = linear - triggerPx;
  const headroom = Math.max(maxPx - triggerPx, 1);
  return Math.min(maxPx, triggerPx + headroom * (extra / (extra + headroom)));
}

export function computePullProgress(
  dampedOffset: number,
  triggerPx: number = PULL_TRIGGER_PX,
): number {
  if (triggerPx <= 0 || dampedOffset <= 0) return 0;
  return Math.min(1, Math.max(0, dampedOffset / triggerPx));
}

export function shouldTriggerPullReload(
  dampedOffset: number,
  triggerPx: number = PULL_TRIGGER_PX,
): boolean {
  return triggerPx > 0 && dampedOffset >= triggerPx;
}

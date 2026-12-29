export const gradingEngineNamesMap = {
  Batch: 'Batch',
  BatchWithSubtasks: 'Batch with Subtasks',
  Interactive: 'Interactive',
  InteractiveWithSubtasks: 'Interactive with Subtasks',
  OutputOnly: 'Output Only',
  OutputOnlyWithSubtasks: 'Output Only with Subtasks',
  Functional: 'Functional',
  FunctionalWithSubtasks: 'Functional with Subtasks',
};

export const ScoringRoundingMode = {
  Round: 'ROUND',
  Floor: 'FLOOR',
};

export const scoringRoundingModeNamesMap = {
  [ScoringRoundingMode.Round]: 'Round to nearest (default)',
  [ScoringRoundingMode.Floor]: 'Round down',
};

export function isInteractive(engine) {
  return engine.startsWith('Interactive');
}

export function isOutputOnly(engine) {
  return engine.startsWith('OutputOnly');
}

export function isFunctional(engine) {
  return engine.startsWith('Functional');
}

export function hasSubtasks(engine) {
  return engine.endsWith('WithSubtasks');
}

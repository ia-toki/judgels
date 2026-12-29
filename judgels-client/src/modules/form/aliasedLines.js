import { Alias } from '../../components/forms/validations';

/**
 * Parses a list with one entry per line, each made of comma-separated elements starting with an alias and a slug.
 * Blank lines are skipped, but still count in the line numbers.
 */
export function parseAliasedLines(text) {
  return text
    .split('\n')
    .map((line, idx) => ({ lineNumber: idx + 1, line: line.trim() }))
    .filter(({ line }) => line.length > 0)
    .map(({ lineNumber, line }) => ({ lineNumber, elements: line.split(',').map(s => s.trim()) }));
}

/** Returns the first error in the list, naming its line, or undefined when there is none. */
export function validateAliasedLines(text, { minElements = 2, maxElements = 2, validateElements = () => undefined }) {
  const aliasLineNumbers = new Map();
  const slugLineNumbers = new Map();

  for (const { lineNumber, elements } of parseAliasedLines(text)) {
    const error =
      validateLength(elements, minElements, maxElements) ||
      validateAlias(elements[0]) ||
      (elements[1] ? undefined : 'Slug is required') ||
      validateElements(elements) ||
      validateUnique('Alias', elements[0], aliasLineNumbers) ||
      validateUnique('Slug', elements[1], slugLineNumbers);
    if (error) {
      return `Line ${lineNumber}: ${error}`;
    }

    aliasLineNumbers.set(elements[0], lineNumber);
    slugLineNumbers.set(elements[1], lineNumber);
  }

  return undefined;
}

function validateLength(elements, min, max) {
  if (elements.length >= min && elements.length <= max) {
    return undefined;
  }
  return `Must contain ${min === max ? min : `${min}-${max}`} comma-separated elements`;
}

function validateAlias(alias) {
  const error = Alias(alias);
  return error && `Alias: ${error}`;
}

function validateUnique(name, value, lineNumbers) {
  return lineNumbers.has(value) ? `${name} ${value} is already used in line ${lineNumbers.get(value)}` : undefined;
}

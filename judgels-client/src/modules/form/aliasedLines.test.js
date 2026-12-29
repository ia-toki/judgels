import { parseAliasedLines, validateAliasedLines } from './aliasedLines';

describe('aliasedLines', () => {
  test('parse', () => {
    expect(parseAliasedLines(' A, hello \n\nB,tree,BUNDLE\n')).toEqual([
      { lineNumber: 1, elements: ['A', 'hello'] },
      { lineNumber: 3, elements: ['B', 'tree', 'BUNDLE'] },
    ]);
  });

  test.each([
    ['A,hello\nB,tree', undefined],
    ['A,hello\n\nB', 'Line 3: Must contain 2 comma-separated elements'],
    ['A,hello\nB,tree,flow', 'Line 2: Must contain 2 comma-separated elements'],
    ['A,hello\nB C,tree', 'Line 2: Alias: Must contain between 1 and 20 alphanumeric characters or dashes'],
    ['A,hello\nB,', 'Line 2: Slug is required'],
    ['A,hello\nB,tree\nA,flow', 'Line 3: Alias A is already used in line 1'],
    ['A,hello\nB,tree\nC,tree', 'Line 3: Slug tree is already used in line 2'],
  ])('validate %j', (text, error) => {
    expect(validateAliasedLines(text, {})).toBe(error);
  });

  test('validate with optional elements', () => {
    const options = {
      maxElements: 3,
      validateElements: elements => (elements[2] === 'bogus' ? 'Bad type' : undefined),
    };
    expect(validateAliasedLines('A,hello\nB,tree,BUNDLE', options)).toBeUndefined();
    expect(validateAliasedLines('A,hello\nB', options)).toBe('Line 2: Must contain 2-3 comma-separated elements');
    expect(validateAliasedLines('A,hello\nB,tree,bogus', options)).toBe('Line 2: Bad type');
  });
});

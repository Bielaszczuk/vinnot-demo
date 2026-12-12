/**
 * Text lengths as the API counts them: in characters (Unicode code points), so an emoji
 * is one character, not the two UTF-16 units `String.length` and `maxLength` count.
 */
export function characterCount(text: string): number {
  return Array.from(text).length;
}

/** Cuts the text at `max` characters, never in the middle of one. */
export function limitCharacters(text: string, max: number): string {
  const characters = Array.from(text);
  return characters.length > max ? characters.slice(0, max).join("") : text;
}

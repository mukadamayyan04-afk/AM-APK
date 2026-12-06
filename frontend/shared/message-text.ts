/**
 * Platform-neutral message text helpers adapted from OpenJarvis frontend.
 * Kept dependency-free so React, Compose/WebView bridge code, and tests can reuse it.
 */

/** Remove model-internal think blocks before rendering or speech output. */
export function stripThinkTags(text: string): string {
  let cleaned = text.replace(/<think>[\s\S]*?<\/think>\s*/gi, '');
  cleaned = cleaned.replace(/^[\s\S]*?<\/think>\s*/i, '');
  return cleaned.trim();
}

/** Convert Markdown-oriented assistant output into readable plain speech text. */
export function toSpeakableText(text: string): string {
  let t = stripThinkTags(text);
  t = t.replace(/```[\s\S]*?```/g, ' (code block omitted). ');
  t = t.replace(/`([^`]*)`/g, '$1');
  t = t.replace(/\[([^\]]+)\]\([^)]+\)/g, '$1');
  t = t.replace(/https?:\/\/\S+/g, '');
  t = t.replace(/^\s{0,3}#{1,6}\s*/gm, '');
  t = t.replace(/^\s*(?:[-*•]|\d+[.)])\s+/gm, '');
  t = t.replace(/\*{1,3}|~~/g, '');
  t = t.replace(/(?<![\p{L}\p{N}])_+|_+(?![\p{L}\p{N}])/gu, '');
  t = t.replace(/[\p{Extended_Pictographic}️‍]/gu, '');
  const lines = t.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
  const sentences = lines.length > 1
    ? lines.map((line) => (/[.!?:;]$/.test(line) ? line : `${line}.`))
    : lines;
  return sentences.join(' ').replace(/\s{2,}/g, ' ').trim();
}

import { gzipSync } from 'node:zlib';

// Java edition NBT subset for structure templates (ints, strings, lists and compounds).
export function encode(root) {
  const chunks = [];
  function number(value, length) {
    const bytes = Buffer.alloc(length);
    bytes.writeUIntBE(value, 0, length);
    chunks.push(bytes);
  }
  function string(value) {
    const bytes = Buffer.from(value, 'ascii');
    number(bytes.length, 2);
    chunks.push(bytes);
  }
  const tag = v => typeof v === 'number' ? 3 : typeof v === 'string' ? 8 : Array.isArray(v) ? 9 : 10;
  function payload(value) {
    switch (tag(value)) {
      case 3: return number(value, 4);
      case 8: return string(value);
      case 9:
        number(value.length ? tag(value[0]) : 0, 1);
        number(value.length, 4);
        return value.forEach(payload);
      default:
        for (const [key, child] of Object.entries(value)) {
          number(tag(child), 1);
          string(key);
          payload(child);
        }
        number(0, 1);
    }
  }
  number(10, 1);
  string('');
  payload(root);
  return gzipSync(Buffer.concat(chunks));
}

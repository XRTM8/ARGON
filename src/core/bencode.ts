/**
 * Robust Bencode Decoder compliant with BitTorrent specification (BEP 0003).
 */
export class BencodeDecoder {
  private pos = 0;
  private depth = 0;
  private readonly maxDepth = 64;
  private readonly data: Uint8Array;
  public rawInfoSlice: Uint8Array | null = null;

  constructor(data: Uint8Array) {
    this.data = data;
  }

  public decode(): any {
    this.pos = 0;
    this.depth = 0;
    this.rawInfoSlice = null;
    return this.parseNext();
  }

  private parseNext(): any {
    if (this.pos >= this.data.length) {
      throw new Error('Unexpected end of Bencode stream');
    }
    if (this.depth > this.maxDepth) {
      throw new Error('Bencode recursion depth limit exceeded (malformed or nested payload)');
    }
    const byte = this.data[this.pos];
    if (byte === 0x69) return this.parseInteger();
    if (byte === 0x6c) return this.parseList();
    if (byte === 0x64) return this.parseDictionary();
    if (byte >= 0x30 && byte <= 0x39) return this.parseByteString();
    throw new Error(`Invalid bencode token at byte ${this.pos}: 0x${byte.toString(16)}`);
  }

  private parseInteger(): number {
    this.pos++;
    const start = this.pos;
    while (this.pos < this.data.length && this.data[this.pos] !== 0x65) {
      this.pos++;
    }
    if (this.pos >= this.data.length) {
      throw new Error('Unterminated bencode integer');
    }
    const str = new TextDecoder('ascii').decode(this.data.subarray(start, this.pos));
    this.pos++;
    return parseInt(str, 10);
  }

  private parseByteString(): Uint8Array {
    const colonIdx = this.indexOfByte(0x3a, this.pos);
    if (colonIdx === -1) {
      throw new Error('Invalid bencode string length prefix');
    }
    const lenStr = new TextDecoder('ascii').decode(this.data.subarray(this.pos, colonIdx));
    const len = parseInt(lenStr, 10);
    if (isNaN(len) || len < 0) {
      throw new Error(`Invalid bencode string length: ${lenStr}`);
    }
    this.pos = colonIdx + 1;
    if (this.pos + len > this.data.length) {
      throw new Error('Bencode string out of bounds');
    }
    const slice = this.data.subarray(this.pos, this.pos + len);
    this.pos += len;
    return slice;
  }

  private parseList(): any[] {
    this.pos++;
    this.depth++;
    const list: any[] = [];
    try {
      while (this.pos < this.data.length && this.data[this.pos] !== 0x65) {
        list.push(this.parseNext());
      }
      if (this.pos >= this.data.length) {
        throw new Error('Unterminated bencode list');
      }
      this.pos++;
      return list;
    } finally {
      this.depth--;
    }
  }

  private parseDictionary(): Record<string, any> {
    this.pos++;
    this.depth++;
    const dict: Record<string, any> = Object.create(null);

    try {
      while (this.pos < this.data.length && this.data[this.pos] !== 0x65) {
        const keyBytes = this.parseByteString();
        const key = new TextDecoder('utf-8').decode(keyBytes);

        const valStartPos = this.pos;
        const val = this.parseNext();
        const valEndPos = this.pos;

        if (key === 'info') {
          this.rawInfoSlice = this.data.subarray(valStartPos, valEndPos);
        }

        if (key !== '__proto__' && key !== 'constructor' && key !== 'prototype') {
          dict[key] = val;
        }
      }

      if (this.pos >= this.data.length) {
        throw new Error('Unterminated bencode dictionary');
      }
      this.pos++;
      return dict;
    } finally {
      this.depth--;
    }
  }

  private indexOfByte(target: number, from: number): number {
    for (let i = from; i < this.data.length; i++) {
      if (this.data[i] === target) return i;
    }
    return -1;
  }
}

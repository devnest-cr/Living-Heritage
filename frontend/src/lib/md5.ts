/**
 * 增量 MD5（RFC 1321），用于大文件分片上传前计算整文件摘要，无需一次性读入内存。
 */

const S = [
  7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
  5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
  4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
  6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
];

const K = new Uint32Array(64);
for (let i = 0; i < 64; i++) {
  K[i] = Math.floor(Math.abs(Math.sin(i + 1)) * 4294967296) >>> 0;
}

function rotl(x: number, c: number): number {
  return ((x << c) | (x >>> (32 - c))) >>> 0;
}

export class MD5 {
  private state = new Uint32Array([0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476]);
  private buffer = new Uint8Array(64);
  private bufferLength = 0;
  private bytesHashed = 0;

  update(data: Uint8Array): this {
    let offset = 0;
    const len = data.length;
    this.bytesHashed += len;

    if (this.bufferLength > 0) {
      const need = 64 - this.bufferLength;
      if (len < need) {
        this.buffer.set(data, this.bufferLength);
        this.bufferLength += len;
        return this;
      }
      this.buffer.set(data.subarray(0, need), this.bufferLength);
      this.processBlock(this.buffer, 0);
      this.bufferLength = 0;
      offset = need;
    }

    while (offset + 64 <= len) {
      this.processBlock(data, offset);
      offset += 64;
    }

    if (offset < len) {
      this.buffer.set(data.subarray(offset), 0);
      this.bufferLength = len - offset;
    }
    return this;
  }

  private processBlock(bytes: Uint8Array, offset: number): void {
    const M = new Uint32Array(16);
    for (let i = 0; i < 16; i++) {
      const j = offset + i * 4;
      M[i] =
        (bytes[j] | (bytes[j + 1] << 8) | (bytes[j + 2] << 16) | (bytes[j + 3] << 24)) >>> 0;
    }

    let a = this.state[0];
    let b = this.state[1];
    let c = this.state[2];
    let d = this.state[3];

    for (let i = 0; i < 64; i++) {
      let f: number;
      let g: number;
      if (i < 16) {
        f = (b & c) | (~b & d);
        g = i;
      } else if (i < 32) {
        f = (d & b) | (~d & c);
        g = (5 * i + 1) % 16;
      } else if (i < 48) {
        f = b ^ c ^ d;
        g = (3 * i + 5) % 16;
      } else {
        f = c ^ (b | ~d);
        g = (7 * i) % 16;
      }
      const tmp = d;
      d = c;
      c = b;
      const sum = (a + f + K[i] + M[g]) >>> 0;
      b = (b + rotl(sum, S[i])) >>> 0;
      a = tmp;
    }

    this.state[0] = (this.state[0] + a) >>> 0;
    this.state[1] = (this.state[1] + b) >>> 0;
    this.state[2] = (this.state[2] + c) >>> 0;
    this.state[3] = (this.state[3] + d) >>> 0;
  }

  /** 返回 32 位小写十六进制摘要（可重复调用，不改变内部状态） */
  hex(): string {
    const clone = new MD5();
    clone.state.set(this.state);
    clone.buffer.set(this.buffer);
    clone.bufferLength = this.bufferLength;
    clone.bytesHashed = this.bytesHashed;

    const totalBits = clone.bytesHashed * 8;
    const padLen = clone.bufferLength < 56 ? 56 - clone.bufferLength : 120 - clone.bufferLength;
    const padding = new Uint8Array(padLen + 8);
    padding[0] = 0x80;
    // 低 32 位放在前面（小端），MD5 使用 64 位长度；文件上限 2GB，高 32 位恒为 0 但也写全
    const low = totalBits >>> 0;
    const high = Math.floor(totalBits / 4294967296) >>> 0;
    padding[padLen] = low & 0xff;
    padding[padLen + 1] = (low >>> 8) & 0xff;
    padding[padLen + 2] = (low >>> 16) & 0xff;
    padding[padLen + 3] = (low >>> 24) & 0xff;
    padding[padLen + 4] = high & 0xff;
    padding[padLen + 5] = (high >>> 8) & 0xff;
    padding[padLen + 6] = (high >>> 16) & 0xff;
    padding[padLen + 7] = (high >>> 24) & 0xff;
    clone.update(padding);

    let out = '';
    for (let i = 0; i < 4; i++) {
      const word = clone.state[i];
      for (let j = 0; j < 4; j++) {
        const byte = (word >>> (j * 8)) & 0xff;
        out += byte.toString(16).padStart(2, '0');
      }
    }
    return out;
  }
}

/** 分块读取文件计算 MD5，可通过 onProgress 汇报 0-1 进度 */
export async function computeFileMd5(
  file: Blob,
  onProgress?: (ratio: number) => void,
  chunkSize = 4 * 1024 * 1024
): Promise<string> {
  const md5 = new MD5();
  let offset = 0;
  while (offset < file.size) {
    const slice = file.slice(offset, Math.min(offset + chunkSize, file.size));
    const buf = await slice.arrayBuffer();
    md5.update(new Uint8Array(buf));
    offset += chunkSize;
    if (onProgress) onProgress(Math.min(offset / file.size, 1));
    // 让出主线程，避免大文件计算时页面卡死
    await new Promise((resolve) => setTimeout(resolve, 0));
  }
  return md5.hex();
}

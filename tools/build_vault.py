"""Authenticated encryption for MOAI GAMER build inputs. Never print keys."""
from pathlib import Path
import os
import sys
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.scrypt import Scrypt

MAGIC = b'MOAI-GAMER-v1\x00'


def transform(mode, purpose, payload, password):
    if purpose not in ('resources', 'signing') or mode not in ('seal', 'open'):
        raise ValueError('Invalid mode or purpose')
    if len(password) < 48 or len(set(password)) < 12:
        raise ValueError('MOAI_BUILD_KEY must contain at least 48 random characters')
    aad = MAGIC + purpose.encode('ascii')
    if mode == 'seal':
        header = os.urandom(28)
    else:
        if not payload.startswith(MAGIC) or len(payload) < len(MAGIC) + 44:
            raise ValueError('Invalid encrypted input')
        header = payload[len(MAGIC):len(MAGIC)+28]
        payload = payload[len(MAGIC)+28:]
    key = Scrypt(salt=header[:16], length=32, n=2**17, r=8, p=1).derive(password)
    cipher = AESGCM(key)
    if mode == 'seal':
        return MAGIC + header + cipher.encrypt(header[16:], payload, aad)
    return cipher.decrypt(header[16:], payload, aad)


if __name__ == '__main__':
    os.umask(0o077)
    mode, purpose, source, dest = sys.argv[1:]
    data = transform(mode, purpose, Path(source).read_bytes(),
                     os.environ.pop('MOAI_BUILD_KEY').encode())
    with Path(dest).open('xb') as out:
        out.write(data)

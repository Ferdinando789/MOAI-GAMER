import secrets
import unittest
from cryptography.exceptions import InvalidTag
from build_vault import transform


class VaultTest(unittest.TestCase):
    def test_integrity(self):
        key = secrets.token_hex(32).encode()
        data = b'test data only'
        sealed = transform('seal', 'resources', data, key)
        self.assertEqual(transform('open', 'resources', sealed, key), data)
        for purpose, blob, password in (
                ('signing', sealed, key),
                ('resources', sealed[:-1], key),
                ('resources', sealed, secrets.token_hex(32).encode())):
            with self.assertRaises(InvalidTag):
                transform('open', purpose, blob, password)
        with self.assertRaises(ValueError):
            transform('seal', 'resources', data, b'short')


if __name__ == '__main__':
    unittest.main()

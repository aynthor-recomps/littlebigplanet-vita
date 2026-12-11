import ctypes, os
MODE_ECB, MODE_CBC, MODE_CTR = 1, 2, 6
block_size = 16
_c = ctypes.CDLL(os.environ.get("LBP_LIBCRYPTO") or "libcrypto_python.so")
for _f in ("EVP_CIPHER_CTX_new", *(f"EVP_aes_{b}_{m}" for b in (128, 192, 256) for m in ("ecb", "cbc", "ctr"))):
    getattr(_c, _f).restype = ctypes.c_void_p
    getattr(_c, _f).argtypes = []
_c.EVP_CipherInit_ex.argtypes = [ctypes.c_void_p] * 3 + [ctypes.c_char_p] * 2 + [ctypes.c_int]
_c.EVP_CIPHER_CTX_set_padding.argtypes = [ctypes.c_void_p, ctypes.c_int]
_c.EVP_CipherUpdate.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.POINTER(ctypes.c_int), ctypes.c_char_p, ctypes.c_int]
_c.EVP_CIPHER_CTX_free.argtypes = [ctypes.c_void_p]


class _Cipher:
    def __init__(self, key, mode, iv):
        self.key, self.mode, self.iv, self.ctx = bytes(key), {MODE_ECB: "ecb", MODE_CBC: "cbc", MODE_CTR: "ctr"}[mode], iv and bytes(iv), None

    def _run(self, data, enc):
        data = bytes(data)
        if not self.ctx:
            self.ctx = _c.EVP_CIPHER_CTX_new()
            cipher = getattr(_c, f"EVP_aes_{len(self.key) * 8}_{self.mode}")()
            if not _c.EVP_CipherInit_ex(self.ctx, cipher, None, self.key, self.iv, enc): raise ValueError("AES")
            _c.EVP_CIPHER_CTX_set_padding(self.ctx, 0)
        if self.mode != "ctr" and len(data) % 16: raise ValueError("data must be a multiple of 16 bytes")
        out = ctypes.create_string_buffer(len(data) + 16); n = ctypes.c_int()
        if not _c.EVP_CipherUpdate(self.ctx, out, ctypes.byref(n), data, len(data)) or n.value != len(data): raise ValueError("AES")
        return out.raw[:n.value]

    def encrypt(self, data): return self._run(data, 1)
    def decrypt(self, data): return self._run(data, 0)
    def __del__(self):
        if self.ctx: _c.EVP_CIPHER_CTX_free(self.ctx)


def new(key, mode, iv=None, counter=None):
    return _Cipher(key, mode, counter if mode == MODE_CTR else iv)

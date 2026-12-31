#!/usr/bin/env python3
"""
从一段秘密文字（GitHub Secret「SIGNING_SEED」）确定性地生成同一把签名钥匙。

同一段文字每次生成的 RSA 私钥和自签名证书完全一样，所以每次 CI 打出来的安装包
签名都一样，新版可以直接覆盖安装。钥匙只在 CI 机器上临时生成、用完即删，
从不提交进仓库，也不打印出来。

用法：SIGNING_SEED=... python3 tools/fixed_key.py 输出路径.p12
输出：PKCS12 文件；口令写到同目录下的 .pass 文件（同样只在 CI 机器上）。
"""
import datetime, hashlib, os, sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import NameOID


class Drbg:
    """SHA-256 计数器流，只依赖种子。"""
    def __init__(self, seed: bytes, label: bytes):
        self.key = hashlib.sha256(b"moyun-duilian/" + label + b"/" + seed).digest()
        self.n = 0

    def bits(self, k: int) -> int:
        out = b""
        while len(out) * 8 < k:
            out += hashlib.sha256(self.key + self.n.to_bytes(8, "big")).digest()
            self.n += 1
        return int.from_bytes(out, "big") >> (len(out) * 8 - k)


SMALL = [p for p in range(3, 2000) if all(p % d for d in range(2, int(p ** 0.5) + 1))]


def probable_prime(n: int, rng: Drbg) -> bool:
    for p in SMALL:
        if n % p == 0:
            return n == p
    d, s = n - 1, 0
    while d % 2 == 0:
        d //= 2
        s += 1
    for _ in range(40):
        a = 2 + rng.bits(n.bit_length() - 1) % (n - 3)
        x = pow(a, d, n)
        if x in (1, n - 1):
            continue
        for _ in range(s - 1):
            x = pow(x, 2, n)
            if x == n - 1:
                break
        else:
            return False
    return True


def prime(bits: int, rng: Drbg, e: int) -> int:
    while True:
        c = rng.bits(bits) | (3 << (bits - 2)) | 1
        if probable_prime(c, rng) and (c - 1) % e != 0:
            return c


def main():
    seed = os.environ.get("SIGNING_SEED", "").encode()
    if len(seed) < 16:
        sys.exit("SIGNING_SEED 太短或没设置")
    out = sys.argv[1]
    e = 65537
    rng = Drbg(seed, b"rsa")
    p = prime(1536, rng, e)
    q = prime(1536, rng, e)
    if p < q:
        p, q = q, p
    n = p * q
    phi = (p - 1) * (q - 1)
    d = pow(e, -1, phi)
    key = rsa.RSAPrivateNumbers(
        p=p, q=q, d=d, dmp1=d % (p - 1), dmq1=d % (q - 1), iqmp=pow(q, -1, p),
        public_numbers=rsa.RSAPublicNumbers(e, n),
    ).private_key()
    name = x509.Name([
        x509.NameAttribute(NameOID.COMMON_NAME, "Moyun Duilian"),
        x509.NameAttribute(NameOID.ORGANIZATION_NAME, "moyun-duilian"),
    ])
    serial = Drbg(seed, b"serial").bits(63) | 1
    cert = (
        x509.CertificateBuilder()
        .subject_name(name).issuer_name(name)
        .public_key(key.public_key())
        .serial_number(serial)
        .not_valid_before(datetime.datetime(2026, 1, 1, tzinfo=datetime.timezone.utc))
        .not_valid_after(datetime.datetime(2076, 1, 1, tzinfo=datetime.timezone.utc))
        .sign(key, hashes.SHA256())  # RSA PKCS#1 v1.5：同样输入，同样签名
    )
    password = hashlib.sha256(b"moyun-duilian/pass/" + seed).hexdigest()[:32]
    blob = pkcs12.serialize_key_and_certificates(
        b"moyun", key, cert, None, serialization.BestAvailableEncryption(password.encode()))
    with open(out, "wb") as f:
        f.write(blob)
    with open(out + ".pass", "w") as f:
        f.write(password)
    # 只打印证书指纹（公开信息），方便核对每次是不是同一把
    fp = cert.fingerprint(hashes.SHA256()).hex(":").upper()
    print("签名证书 SHA-256：" + fp)


if __name__ == "__main__":
    main()

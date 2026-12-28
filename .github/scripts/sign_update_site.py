#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Sign the plugins and features of a p2 update site with a PGP key.

EDT checks these signatures while it installs: a file changed after signing is refused, and the user is asked once
whether the key is trusted. p2 reads them from artifacts.xml: 'pgp.signatures' of an artifact is its detached
signature, 'pgp.publicKeys' of the repository holds the public key.

    PGP_SIGNING_KEY=<armored secret subkey> PGP_PASSPHRASE=<password> PGP_FINGERPRINT=<of the primary key> \\
        python3 sign_update_site.py <update site folder>

The key is imported into a temporary GnuPG home that is removed at the end. It must contain a signing subkey without the
secret part of the primary key: the primary key stays with its owner.
"""
import io
import lzma
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

XML = "artifacts.xml"
FOLDERS = {"osgi.bundle": "plugins", "org.eclipse.update.feature": "features"}
SAFE_NAME = re.compile(r"[A-Za-z0-9_.-]+")


class SigningError(Exception):
    pass


class Gpg:
    def __init__(self, home, passphrase):
        self.env = {**os.environ, "GNUPGHOME": str(home), "LC_ALL": "C"}
        for name in ("PGP_SIGNING_KEY", "PGP_PASSPHRASE"):
            self.env.pop(name, None)
        self.passphrase = passphrase

    def run(self, *args, data=b"", unlock=False):
        command = ["gpg", "--batch", "--no-tty", "--quiet"]
        if unlock:
            # The password goes through stdin, never through the command line, which other processes can read.
            command += ["--pinentry-mode", "loopback", "--passphrase-fd", "0"]
            data = self.passphrase.encode("utf-8") + b"\n"
        result = subprocess.run(command + list(args), input=data, env=self.env, capture_output=True, check=False)
        if result.returncode:
            raise SigningError(f"gpg {args[0]} failed: {result.stderr.decode('utf-8', 'replace').strip()}")
        return result.stdout

    def stop(self):
        subprocess.run(["gpgconf", "--kill", "gpg-agent"], env=self.env, capture_output=True, check=False)


def signing_subkey(gpg, fingerprint):
    """Returns the fingerprint of the only usable signing subkey of the expected primary key."""
    wanted = re.sub(r"\s", "", fingerprint).upper()
    if not re.fullmatch(r"[0-9A-F]{40}", wanted):
        raise SigningError("PGP_FINGERPRINT must be the 40 hexadecimal digits of the primary key's fingerprint")
    rows = [line.split(":") for line in gpg.run("--list-secret-keys", "--with-colons").decode().splitlines()]
    primary, current, subkeys = [], None, []
    for row in rows:
        if row[0] in ("sec", "ssb"):
            current = row
        elif row[0] == "fpr" and current is not None:
            if current[0] == "sec":
                primary.append((row[9], current))
            elif current[1] not in ("e", "r", "i") and "s" in current[11] and current[14] != "#":
                subkeys.append(row[9])
            current = None
    if [found for found, _ in primary] != [wanted]:
        raise SigningError("The signing key does not belong to the primary key named by PGP_FINGERPRINT")
    if primary[0][1][14] != "#":
        raise SigningError("The secret part of the primary key is present. Export only the signing subkey: "
                           "gpg --armor --export-secret-subkeys <subkey>!")
    if len(subkeys) != 1:
        raise SigningError(f"Expected one valid signing subkey, found {len(subkeys)}. Has it expired?")
    return subkeys[0]


def read_artifacts(site):
    with zipfile.ZipFile(site / "artifacts.jar") as archive:
        return archive.read(XML)


def artifact_file(site, artifact):
    folder = FOLDERS.get(artifact.get("classifier"))
    name = f"{artifact.get('id')}_{artifact.get('version')}"
    if folder is None or not SAFE_NAME.fullmatch(name):
        raise SigningError(f"Unexpected artifact {artifact.get('classifier')} {name}")
    return site / folder / f"{name}.jar"


def set_property(owner, name, value):
    properties = owner.find("properties")
    if properties is None:
        raise SigningError("An element of artifacts.xml has no properties")
    if any(item.get("name") == name for item in properties):
        raise SigningError(f"The update site is already signed: {name} is present")
    ET.SubElement(properties, "property", {"name": name, "value": value})
    properties.set("size", str(len(properties)))


def write_artifacts(site, root):
    body = (b"<?xml version='1.0' encoding='UTF-8'?>\n<?artifactRepository version='1.1.0'?>\n"
            + ET.tostring(root, encoding="utf-8") + b"\n")
    packed = io.BytesIO()
    with zipfile.ZipFile(packed, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr(XML, body)
    (site / "artifacts.jar").write_bytes(packed.getvalue())
    (site / f"{XML}.xz").write_bytes(lzma.compress(body))


def sign(site, gpg, fingerprint):
    subkey = signing_subkey(gpg, fingerprint)
    root = ET.fromstring(read_artifacts(site))
    artifacts = root.findall("artifacts/artifact")
    files = [artifact_file(site, artifact) for artifact in artifacts]
    present = {path for folder in FOLDERS.values() for path in (site / folder).glob("*")}
    if not files or set(files) != present:
        raise SigningError("artifacts.xml does not list exactly the files of plugins and features")
    for artifact, path in zip(artifacts, files):
        content = path.read_bytes()
        # The trailing "!" makes gpg use this very subkey.
        with tempfile.TemporaryDirectory() as work:
            source, output = Path(work, "content"), Path(work, "signature")
            source.write_bytes(content)
            gpg.run("--armor", "--local-user", subkey + "!", "--output", output.as_posix(), "--detach-sign",
                    source.as_posix(), unlock=True)
            gpg.run("--verify", output.as_posix(), source.as_posix())
            set_property(artifact, "pgp.signatures", output.read_text(encoding="ascii"))
        print(f"signed {path.name}")
    public = gpg.run("--armor", "--export", re.sub(r"\s", "", fingerprint)).decode("ascii")
    set_property(root, "pgp.publicKeys", public)
    write_artifacts(site, root)
    print(f"signing subkey {subkey}")


def main(args):
    if len(args) != 1:
        raise SigningError("Usage: sign_update_site.py <update site folder>")
    values = [os.environ.get(name, "") for name in ("PGP_SIGNING_KEY", "PGP_PASSPHRASE", "PGP_FINGERPRINT")]
    if not all(values):
        raise SigningError("Set the secrets PGP_SIGNING_KEY and PGP_PASSPHRASE and the variable PGP_FINGERPRINT "
                           "of the environment 'release'")
    key, passphrase, fingerprint = values
    # A short path: the agent's socket lies in this folder, and its path is limited to about 100 characters.
    with tempfile.TemporaryDirectory(prefix="gpg", ignore_cleanup_errors=True) as home:
        os.chmod(home, 0o700)
        gpg = Gpg(home, passphrase)
        try:
            gpg.run("--import", data=key.encode("utf-8"))
            sign(Path(args[0]), gpg, fingerprint)
        finally:
            gpg.stop()


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except SigningError as error:
        print(f"::error::{error}", file=sys.stderr)
        sys.exit(1)

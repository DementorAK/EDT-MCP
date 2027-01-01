"""
e2e tests for modify_metadata: the `content` of a common picture (kind: write-metadata).

The image is a blob beside the object, saved as Picture.<extension>. It is loaded from a file inside an
Allowed root; the format is read from the content, so each test writes real bytes of that format.
"""

import base64
import io
import os
import shutil
import struct
import tempfile
import zipfile
import zlib

from harness import (PROJECT, PROJECT_DIR, assert_contains, assert_error, assert_ok, assert_tree_unchanged, call,
                     e2e_test, rooted, tree_snapshot, wait_for_project_ready, wait_until)

SVG = b'<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8"><rect width="8" height="8"/></svg>'
GIF = base64.b64decode("R0lGODlhAQABAIAAAAAAAP///yH5BAAAAAAALAAAAAABAAEAAAIBRAA7")


def _png(size=8):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    rows = b"".join(b"\0" + b"\x20\x80\xc0" * size for _ in range(size))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


def _bmp(size=8):
    data = (b"\xc0\x80\x20" * size + b"\0" * (-size * 3 % 4)) * size
    return (b"BM" + struct.pack("<IHHI", 54 + len(data), 0, 0, 54)
            + struct.pack("<IiiHHIIiiII", 40, size, size, 1, 24, 0, len(data), 2835, 2835, 0, 0) + data)


def _ico():
    png = _png(16)
    return struct.pack("<HHH", 0, 1, 1) + struct.pack("<BBBBHHII", 16, 16, 0, 0, 1, 24, len(png), 22) + png


def _set(*entries):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, data in entries:
            archive.writestr(name, data)
    return out.getvalue()


MANIFEST = (b'<?xml version="1.0" encoding="UTF-8"?>\n<Picture>\n\t<PictureVariant name="100.png" screenDensity="mdpi"/>'
            b'\n\t<PictureVariant name="200.png" screenDensity="xdpi"/>\n</Picture>\n')


def _stored(name):
    folder = os.path.join(PROJECT_DIR, "src", "CommonPictures", name)
    return sorted(f for f in os.listdir(folder) if f.startswith("Picture.")) if os.path.isdir(folder) else []


def _await_stored(name, expected, data=None):
    def settled():
        if _stored(name) != expected:
            return False
        if data is None:
            return True
        with open(os.path.join(PROJECT_DIR, "src", "CommonPictures", name, expected[0]), "rb") as f:
            return f.read() == data
    wait_until("%s to hold %r" % (name, expected), settled, 20)
    assert settled(), "%s must hold %r, has %r" % (name, expected, _stored(name))


def _set_content(name, value, *more):
    return call("modify_metadata", {"projectName": PROJECT, "fqn": "CommonPicture." + name,
                                    "properties": [{"name": "content", "value": value}] + list(more)})


def _seed(name):
    assert_ok(call("create_metadata", {"projectName": PROJECT, "fqn": "CommonPicture." + name}), name)
    wait_for_project_ready()


@e2e_test(tool="modify_metadata", kind="write-metadata")
def test_picture_content_is_loaded_replaced_and_cleared():
    name = "E2EPicture"
    _seed(name)
    scratch = tempfile.mkdtemp(prefix="e2e-picture-")
    try:
        # The last file lies about its format: what it holds decides how it is stored.
        for file_name, extension, data in (("a.png", "png", _png()), ("a.svg", "svg", SVG), ("a.gif", "gif", GIF),
                                           ("a.bmp", "bmp", _bmp()), ("a.ico", "ico", _ico()),
                                           ("named.svg", "png", _png(16))):
            path = os.path.join(scratch, file_name)
            with open(path, "wb") as f:
                f.write(data)
            r = _set_content(name, {"file": rooted(path)})
            assert_ok(r, "load " + file_name)
            assert r.structured["applied"] == ["content"], r.structured
            _await_stored(name, ["Picture." + extension], data)

        path = os.path.join(scratch, "set.zip")
        with open(path, "wb") as f:
            f.write(_set(("manifest.xml", MANIFEST), ("100.png", _png(16)), ("200.png", _png(32))))
        assert_ok(_set_content(name, {"file": rooted(path)}), "load a picture set")
        _await_stored(name, ["Picture.zip"])
        r = call("get_common_pictures", {"projectName": PROJECT, "fqn": "CommonPicture." + name, "variant": "200.png"})
        assert_ok(r, "read the set back")
        assert sorted(v["name"] for v in r.structured["variants"]) == ["100.png", "200.png"], r.structured

        russian = "\u041e\u0431\u0449\u0430\u044f\u041a\u0430\u0440\u0442\u0438\u043d\u043a\u0430." + name
        assert_ok(call("modify_metadata", {"projectName": PROJECT, "fqn": russian,
                                           "properties": [{"name": "content", "value": {"clear": True}}]}), "clear")
        _await_stored(name, [])
        assert_ok(_set_content(name, {"clear": True}), "clearing an empty picture")
    finally:
        shutil.rmtree(scratch, ignore_errors=True)


@e2e_test(tool="modify_metadata", kind="write-metadata")
def test_picture_content_refusals_keep_the_old_image():
    name = "E2EPictureKept"
    _seed(name)
    scratch = tempfile.mkdtemp(prefix="e2e-picture-")
    try:
        def write(file_name, data):
            path = os.path.join(scratch, file_name)
            with open(path, "wb") as f:
                f.write(data)
            return rooted(path)

        assert_ok(_set_content(name, {"file": write("ok.png", _png())}), "the image to keep")
        _await_stored(name, ["Picture.png"], _png())
        before = tree_snapshot()
        for value, says in ((write("text.png", b"password=1"), "not a usable picture"),
                            (write("cut.png", _png()[:45]), "not a usable picture"),
                            (write("plain.zip", _set(("a.png", _png()))), "manifest.xml"),
                            (write("big.png", _png() + b"\0" * (10 * 1024 * 1024)), "larger than 10 MB"),
                            (rooted(scratch) + "/missing.png", "not found"),
                            (os.path.join(scratch, "ok.png"), "root")):
            assert_contains(assert_error(_set_content(name, {"file": value}), value), says)
        assert_contains(assert_error(_set_content(name, rooted(scratch) + "/ok.png"), "a bare string"), "{file:")
        assert_contains(assert_error(_set_content(name, {"clear": True}, {"name": "comment", "value": "x"}),
                                     "a mixed call"), "separately")
        assert_tree_unchanged(before, "a refused image must change nothing")
        r = call("get_metadata_details", {"projectName": PROJECT, "objectFqns": ["CommonPicture." + name],
                                          "assignable": True})
        assert_ok(r, "the settable properties")
        assert_contains(r.text, "| content |")
    finally:
        shutil.rmtree(scratch, ignore_errors=True)

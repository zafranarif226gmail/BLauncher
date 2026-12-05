"""Read class/JNI declarations and real ELF tool output; never load or execute a native library.
Static observations are NOT source provenance, JNI correctness or Android runtime certification.
"""
from collections import Counter
import re
import struct


class ClassReader:
    def __init__(self, data):
        self.data, self.pos = data, 0

    def take(self, count):
        if count < 0 or self.pos + count > len(self.data):
            raise ValueError("Truncated class file")
        result = self.data[self.pos:self.pos + count]
        self.pos += count
        return result

    def u1(self):
        return self.take(1)[0]

    def u2(self):
        return struct.unpack(">H", self.take(2))[0]

    def u4(self):
        return struct.unpack(">I", self.take(4))[0]


def inspect_class(data):
    reader = ClassReader(data)
    if reader.take(4) != b"\xca\xfe\xba\xbe":
        raise ValueError("Not a Java class")
    minor, major = reader.u2(), reader.u2()
    pool = [None] * reader.u2()
    index = 1
    while index < len(pool):
        tag = reader.u1()
        if tag == 1:
            pool[index] = reader.take(reader.u2()).decode("utf-8", errors="replace")
        elif tag in (3, 4):
            reader.take(4)
        elif tag in (5, 6):
            reader.take(8)
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            pool[index] = (tag, reader.u2())
        elif tag in (9, 10, 11, 12, 17, 18):
            reader.take(4)
        elif tag == 15:
            reader.take(3)
        else:
            raise ValueError(f"Unsupported class constant tag {tag}")
        index += 1
    reader.u2()  # access flags
    this_class = reader.u2()
    reader.u2()  # super class
    name = pool[pool[this_class][1]]
    reader.take(reader.u2() * 2)

    def attributes():
        for _ in range(reader.u2()):
            reader.u2()
            reader.take(reader.u4())

    for _ in range(reader.u2()):
        reader.take(6)
        attributes()
    methods = []
    for _ in range(reader.u2()):
        access, method, descriptor = reader.u2(), reader.u2(), reader.u2()
        methods.append({"name": pool[method], "descriptor": pool[descriptor], "native": bool(access & 0x100), "static": bool(access & 8)})
        attributes()
    attributes()
    if reader.pos != len(data):
        raise ValueError("Trailing bytes in class file")
    natives = [m for m in methods if m["native"]]
    counts = Counter(m["name"] for m in methods)
    for method in natives:
        short = "Java_" + jni_mangle(name) + "_" + jni_mangle(method["name"])
        args = method["descriptor"].split("(", 1)[1].split(")", 1)[0]
        method["jni_short_name"] = short
        method["jni_long_name"] = short + "__" + jni_mangle(args)
        method["overloaded"] = counts[method["name"]] > 1
    strings = [s for s in pool if isinstance(s, str)]
    return {"class": name, "major": major, "minor": minor, "native_methods": natives,
            "loader_strings": [s for s in strings if re.search(r"(?i)(krunch|loadlibrary|os\.name|os\.arch|java\.io\.tmpdir|linux|aarch64|amd64|darwin|\.so$|\.dll$|\.dylib$)", s)][:100]}


def jni_mangle(text):
    result = ""
    encoded = text.encode("utf-16-be")
    for offset in range(0, len(encoded), 2):
        code = int.from_bytes(encoded[offset:offset + 2], "big")
        char = chr(code)
        if char.isascii() and char.isalnum():
            result += char
        elif char == "/":
            result += "_"
        elif char == "_":
            result += "_1"
        elif char == ";":
            result += "_2"
        elif char == "[":
            result += "_3"
        else:
            result += f"_0{code:04x}"
    return result


def inspect_readelf(text):
    """Parse NDK llvm-readelf output, not raw-file fake marker strings."""
    needed = re.findall(r"\(NEEDED\)\s+Shared library: \[([^\]]+)\]", text)
    exports = sorted(set(line.split()[-1].split("@")[0] for line in text.splitlines()
                         if "UND" not in line.split() and re.search(r"\b(?:Java_[A-Za-z0-9_]+|JNI_OnLoad|JNI_OnUnload)(?:\s|$|@)", line)))
    blockers = []
    if not re.search(r"Class:\s+ELF64\b", text):
        blockers.append("Not ELF64")
    if not re.search(r"Machine:\s+AArch64\b", text):
        blockers.append("Not AArch64")
    if not re.search(r"Type:\s+DYN\b", text):
        blockers.append("Not a shared-object ELF")
    if "GLIBC_" in text or any(lib in needed for lib in ("libc.so.6", "libm.so.6", "libdl.so.2", "libpthread.so.0", "libstdc++.so.6", "libgcc_s.so.1")):
        blockers.append("Desktop glibc/GNU runtime dependency")
    # Do not treat an Android string/note as sufficient evidence of an Android source build.
    return {"needed": needed, "jni_exports": exports, "static_blockers": blockers,
            "static_architecture_and_glibc_checks_passed": not blockers,
            "android_provenance_verified": False, "jni_runtime_verified": False,
            "scope": "ELF dynamic-symbol/dependency inspection only; no library is executed. A passing static screen is not Android compatibility."}

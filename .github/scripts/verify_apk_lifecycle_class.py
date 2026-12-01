"""Check that required Navigation3/Lifecycle classes are packaged and the reported
legacy Navigation3 class is not left as an unresolved DEX reference.
"""

import struct
import sys
import zipfile

REQUIRED_CLASSES = {
    "androidx.lifecycle.compose.RememberLifecycleOwnerKt":
        b"Landroidx/lifecycle/compose/RememberLifecycleOwnerKt;",
    "androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecoratorKt":
        b"Landroidx/lifecycle/viewmodel/navigation3/ViewModelStoreNavEntryDecoratorKt;",
    "androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecorator":
        b"Landroidx/lifecycle/viewmodel/navigation3/ViewModelStoreNavEntryDecorator;",
    "androidx.navigation3.runtime.NavEntryDecorator":
        b"Landroidx/navigation3/runtime/NavEntryDecorator;",
}

# Navigation3 1.2 removed the old top-level navEntryDecorator function, whose
# generated JVM facade was NavEntryDecoratorKt. If an APK still references that
# facade but does not define it, ART can fail while resolving the ViewModelStore
# decorator—the class-not-found crash this check is intended to catch.
LEGACY_DECORATOR_FACADE = b"Landroidx/navigation3/runtime/NavEntryDecoratorKt;"


def read_uleb128(data: bytes, offset: int) -> tuple[int, int]:
    value = 0
    shift = 0
    while True:
        if offset >= len(data):
            raise ValueError("Truncated DEX ULEB128 value")
        byte = data[offset]
        offset += 1
        value |= (byte & 0x7F) << shift
        if byte < 0x80:
            return value, offset
        shift += 7
        if shift > 35:
            raise ValueError("Invalid DEX ULEB128 value")


def _string_data(dex: bytes, string_index: int, string_count: int, string_offset: int) -> bytes:
    if string_index >= string_count:
        raise ValueError("DEX type references an invalid string index")
    data_offset = struct.unpack_from("<I", dex, string_offset + string_index * 4)[0]
    if data_offset >= len(dex):
        raise ValueError("DEX string data offset is out of bounds")
    _, data_offset = read_uleb128(dex, data_offset)
    end = dex.find(b"\0", data_offset)
    if end < 0:
        raise ValueError("DEX string is missing its terminator")
    return dex[data_offset:end]


def dex_class_metadata(dex: bytes) -> tuple[set[bytes], set[bytes]]:
    """Return (defined class descriptors, all referenced type descriptors)."""
    if len(dex) < 0x70 or dex[:4] != b"dex\n":
        raise ValueError("APK contains an invalid or truncated DEX file")

    string_count, string_offset = struct.unpack_from("<II", dex, 0x38)
    type_count, type_offset = struct.unpack_from("<II", dex, 0x40)
    class_count, class_offset = struct.unpack_from("<II", dex, 0x60)

    if string_offset + string_count * 4 > len(dex):
        raise ValueError("DEX string table is out of bounds")
    if type_offset + type_count * 4 > len(dex):
        raise ValueError("DEX type table is out of bounds")
    if class_offset + class_count * 32 > len(dex):
        raise ValueError("DEX class table is out of bounds")

    type_descriptors: list[bytes] = []
    for type_index in range(type_count):
        descriptor_index = struct.unpack_from("<I", dex, type_offset + type_index * 4)[0]
        type_descriptors.append(
            _string_data(dex, descriptor_index, string_count, string_offset)
        )

    defined_classes: set[bytes] = set()
    for class_index in range(class_count):
        type_index = struct.unpack_from("<I", dex, class_offset + class_index * 32)[0]
        if type_index >= type_count:
            raise ValueError("DEX class references an invalid type index")
        defined_classes.add(type_descriptors[type_index])

    return defined_classes, set(type_descriptors)


def verify_apk(apk_path: str) -> None:
    found_classes: set[bytes] = set()
    referenced_types: set[bytes] = set()
    dex_count = 0

    with zipfile.ZipFile(apk_path) as apk:
        dex_names = [
            name
            for name in apk.namelist()
            if name == "classes.dex"
            or (
                name.startswith("classes")
                and name.endswith(".dex")
                and name[7:-4].isdigit()
            )
        ]
        for dex_name in dex_names:
            defined, referenced = dex_class_metadata(apk.read(dex_name))
            dex_count += 1
            found_classes.update(defined)
            referenced_types.update(referenced)

    if dex_count == 0:
        raise SystemExit("APK contains no DEX files")

    missing_classes = sorted(
        name for name, descriptor in REQUIRED_CLASSES.items() if descriptor not in found_classes
    )
    unresolved_legacy_facade = (
        LEGACY_DECORATOR_FACADE in referenced_types
        and LEGACY_DECORATOR_FACADE not in found_classes
    )

    failures = []
    if missing_classes:
        failures.append("missing required DEX class(es): " + ", ".join(missing_classes))
    if unresolved_legacy_facade:
        failures.append(
            "DEX references the removed androidx.navigation3.runtime.NavEntryDecoratorKt "
            "facade without packaging its definition"
        )
    if failures:
        message = "APK verification failed: " + "; ".join(failures)
        annotation = message.replace("%", "%25").replace("\r", "").replace("\n", " ")
        print(f"::error title=APK compatibility verification::{annotation}")
        raise SystemExit(message)

    print(
        "Verified Navigation3 NavEntryDecorator and Lifecycle Navigation3/Compose classes "
        "across APK DEX files; no unresolved legacy NavEntryDecoratorKt reference."
    )


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(f"Usage: {sys.argv[0]} <apk>")
    verify_apk(sys.argv[1])

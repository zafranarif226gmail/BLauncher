"""Verify Navigation3/Lifecycle classes required by the launcher are packaged in an APK."""

import struct
import sys
import zipfile

TARGET_DESCRIPTORS = {
    "androidx.lifecycle.compose.RememberLifecycleOwnerKt":
        b"Landroidx/lifecycle/compose/RememberLifecycleOwnerKt;",
    "androidx.navigation3.runtime.NavEntryDecoratorKt":
        b"Landroidx/navigation3/runtime/NavEntryDecoratorKt;",
}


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


def dex_defines_target(dex: bytes, target_descriptor: bytes) -> bool:
    if len(dex) < 0x70 or dex[:3] != b"dex":
        return False

    try:
        string_count, string_offset = struct.unpack_from("<II", dex, 0x38)
        type_count, type_offset = struct.unpack_from("<II", dex, 0x40)
        class_count, class_offset = struct.unpack_from("<II", dex, 0x60)

        if class_offset + class_count * 32 > len(dex):
            return False
        if type_offset + type_count * 4 > len(dex):
            return False
        if string_offset + string_count * 4 > len(dex):
            return False

        for index in range(class_count):
            class_index = struct.unpack_from("<I", dex, class_offset + index * 32)[0]
            if class_index >= type_count:
                continue

            descriptor_index = struct.unpack_from(
                "<I", dex, type_offset + class_index * 4
            )[0]
            if descriptor_index >= string_count:
                continue

            string_data_offset = struct.unpack_from(
                "<I", dex, string_offset + descriptor_index * 4
            )[0]
            _, string_data_offset = read_uleb128(dex, string_data_offset)
            string_end = dex.find(bytes((0,)), string_data_offset)
            if string_end >= 0 and dex[string_data_offset:string_end] == target_descriptor:
                return True
    except (IndexError, struct.error, ValueError):
        return False

    return False


def verify_apk(apk_path: str) -> None:
    found_targets: set[str] = set()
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
            dex = apk.read(dex_name)
            for target_name, descriptor in TARGET_DESCRIPTORS.items():
                if target_name not in found_targets and dex_defines_target(dex, descriptor):
                    found_targets.add(target_name)
            if len(found_targets) == len(TARGET_DESCRIPTORS):
                break

    missing_targets = sorted(set(TARGET_DESCRIPTORS) - found_targets)
    if missing_targets:
        raise SystemExit(
            "APK is missing required DEX class(es): "
            + ", ".join(missing_targets)
            + ". Check that the matching Lifecycle 2.11.0 and Navigation3 1.2.0 artifacts are packaged."
        )

    print("Verified Navigation3 NavEntryDecorator and Lifecycle RememberLifecycleOwner classes in APK DEX.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(f"Usage: {sys.argv[0]} <apk>")
    verify_apk(sys.argv[1])

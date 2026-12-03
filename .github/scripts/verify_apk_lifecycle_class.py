"""Check required Navigation3/Compose DEX symbols and reject unresolved ABI references."""

import struct
import sys
import zipfile

# Match only classes present in the API-21-compatible Lifecycle/Navigation3 pins.
REQUIRED_CLASSES = {
    "androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecoratorKt":
        b"Landroidx/lifecycle/viewmodel/navigation3/ViewModelStoreNavEntryDecoratorKt;",
    "androidx.navigation3.runtime.NavEntryDecorator":
        b"Landroidx/navigation3/runtime/NavEntryDecorator;",
}

# Navigation3 1.0.0-alpha06 calls this Compose 1.9+ overload from
# SavedStateNavEntryDecorator. Compose Runtime 1.8.3 lacks the method, so the APK
# compiles but crashes at startup with NoSuchMethodError.
REMEMBER_SAVEABLE_STATE_SAVER_METHOD = (
    b"Landroidx/compose/runtime/saveable/RememberSaveableKt;",
    b"rememberSaveable",
    b"([Ljava/lang/Object;"
    b"Landroidx/compose/runtime/saveable/Saver;"
    b"Lkotlin/jvm/functions/Function0;"
    b"Landroidx/compose/runtime/Composer;I)"
    b"Landroidx/compose/runtime/MutableState;",
)

# Guide and other local Compose libraries must compile against the same UI API
# that the APK packages. A newer BOM can inline a call to this getter into
# GuideHostKt while the app's API-21 pin packages an older Compose UI without it.
COMPOSE_UI_APPLY_ON_DEACTIVATED_NODE_ASSERTION = (
    b"Landroidx/compose/ui/node/ComposeUiNode$Companion;",
    b"getApplyOnDeactivatedNodeAssertion",
    b"()Lkotlin/jvm/functions/Function1;",
)

# Navigation3 1.2 removed the old top-level navEntryDecorator function, whose
# generated JVM facade was NavEntryDecoratorKt. If an APK still references that
# facade but does not define it, ART can fail while resolving the ViewModelStore
# decorator—the class-not-found crash this check is intended to catch.
LEGACY_DECORATOR_FACADE = b"Landroidx/navigation3/runtime/NavEntryDecoratorKt;"

COMPOSE_PACKAGE_PREFIXES = (
    b"Landroidx/compose/",
    b"Lorg/jetbrains/compose/",
)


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


def _method_definitions(
    dex: bytes,
    class_offset: int,
    class_count: int,
    type_descriptors: list[bytes],
    method_ids: list[tuple[bytes, bytes, bytes]],
) -> set[tuple[bytes, bytes, bytes]]:
    """Return method signatures actually defined in class_data_items."""
    definitions: set[tuple[bytes, bytes, bytes]] = set()

    for class_index in range(class_count):
        item_offset = class_offset + class_index * 32
        type_index = struct.unpack_from("<I", dex, item_offset)[0]
        class_data_offset = struct.unpack_from("<I", dex, item_offset + 24)[0]
        if type_index >= len(type_descriptors):
            raise ValueError("DEX class references an invalid type index")
        if class_data_offset == 0:
            continue
        if class_data_offset >= len(dex):
            raise ValueError("DEX class data offset is out of bounds")

        static_fields, class_data_offset = read_uleb128(dex, class_data_offset)
        instance_fields, class_data_offset = read_uleb128(dex, class_data_offset)
        direct_methods, class_data_offset = read_uleb128(dex, class_data_offset)
        virtual_methods, class_data_offset = read_uleb128(dex, class_data_offset)

        for _ in range(static_fields + instance_fields):
            _, class_data_offset = read_uleb128(dex, class_data_offset)  # field_idx_diff
            _, class_data_offset = read_uleb128(dex, class_data_offset)  # access_flags

        for method_count in (direct_methods, virtual_methods):
            method_index = 0
            for _ in range(method_count):
                method_index_diff, class_data_offset = read_uleb128(dex, class_data_offset)
                method_index += method_index_diff
                _, class_data_offset = read_uleb128(dex, class_data_offset)  # access_flags
                _, class_data_offset = read_uleb128(dex, class_data_offset)  # code_off
                if method_index >= len(method_ids):
                    raise ValueError("DEX class data references an invalid method index")
                method_owner, method_name, method_descriptor = method_ids[method_index]
                if method_owner != type_descriptors[type_index]:
                    raise ValueError("DEX class data method owner does not match its class")
                definitions.add((method_owner, method_name, method_descriptor))

    return definitions


def dex_class_metadata(
    dex: bytes,
) -> tuple[
    set[bytes],
    set[bytes],
    set[tuple[bytes, bytes, bytes]],
    set[tuple[bytes, bytes, bytes]],
]:
    """Return defined classes/types and both referenced and defined method signatures."""
    if len(dex) < 0x70 or dex[:4] != b"dex\n":
        raise ValueError("APK contains an invalid or truncated DEX file")

    string_count, string_offset = struct.unpack_from("<II", dex, 0x38)
    type_count, type_offset = struct.unpack_from("<II", dex, 0x40)
    proto_count, proto_offset = struct.unpack_from("<II", dex, 0x48)
    method_count, method_offset = struct.unpack_from("<II", dex, 0x58)
    class_count, class_offset = struct.unpack_from("<II", dex, 0x60)

    if string_offset + string_count * 4 > len(dex):
        raise ValueError("DEX string table is out of bounds")
    if type_offset + type_count * 4 > len(dex):
        raise ValueError("DEX type table is out of bounds")
    if proto_offset + proto_count * 12 > len(dex):
        raise ValueError("DEX proto table is out of bounds")
    if method_offset + method_count * 8 > len(dex):
        raise ValueError("DEX method table is out of bounds")
    if class_offset + class_count * 32 > len(dex):
        raise ValueError("DEX class table is out of bounds")

    type_descriptors: list[bytes] = []
    for type_index in range(type_count):
        descriptor_index = struct.unpack_from("<I", dex, type_offset + type_index * 4)[0]
        type_descriptors.append(
            _string_data(dex, descriptor_index, string_count, string_offset)
        )

    proto_descriptors: list[bytes] = []
    for proto_index in range(proto_count):
        _, return_type_index, parameters_offset = struct.unpack_from(
            "<III", dex, proto_offset + proto_index * 12
        )
        if return_type_index >= type_count:
            raise ValueError("DEX proto references an invalid return type")
        parameters = []
        if parameters_offset:
            if parameters_offset + 4 > len(dex):
                raise ValueError("DEX proto parameter list is out of bounds")
            parameter_count = struct.unpack_from("<I", dex, parameters_offset)[0]
            parameter_start = parameters_offset + 4
            if parameter_start + parameter_count * 2 > len(dex):
                raise ValueError("DEX proto parameter types are out of bounds")
            for parameter_index in range(parameter_count):
                parameter_offset = parameter_start + parameter_index * 2
                type_index = struct.unpack_from("<H", dex, parameter_offset)[0]
                if type_index >= type_count:
                    raise ValueError("DEX proto references an invalid parameter type")
                parameters.append(type_descriptors[type_index])
        proto_descriptors.append(
            b"(" + b"".join(parameters) + b")" + type_descriptors[return_type_index]
        )

    method_ids: list[tuple[bytes, bytes, bytes]] = []
    for method_index in range(method_count):
        owner_index, proto_index, name_index = struct.unpack_from(
            "<HHI", dex, method_offset + method_index * 8
        )
        if owner_index >= type_count or proto_index >= proto_count:
            raise ValueError("DEX method references an invalid owner or proto")
        method_ids.append((
            type_descriptors[owner_index],
            _string_data(dex, name_index, string_count, string_offset),
            proto_descriptors[proto_index],
        ))

    defined_classes: set[bytes] = set()
    for class_index in range(class_count):
        type_index = struct.unpack_from("<I", dex, class_offset + class_index * 32)[0]
        if type_index >= type_count:
            raise ValueError("DEX class references an invalid type index")
        defined_classes.add(type_descriptors[type_index])

    defined_methods = _method_definitions(
        dex, class_offset, class_count, type_descriptors, method_ids
    )
    return defined_classes, set(type_descriptors), defined_methods, set(method_ids)


def verify_apk(apk_path: str) -> None:
    found_classes: set[bytes] = set()
    referenced_types: set[bytes] = set()
    referenced_methods: set[tuple[bytes, bytes, bytes]] = set()
    found_methods: set[tuple[bytes, bytes, bytes]] = set()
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
            defined, referenced, methods, method_ids = dex_class_metadata(apk.read(dex_name))
            dex_count += 1
            found_classes.update(defined)
            referenced_types.update(referenced)
            referenced_methods.update(method_ids)
            found_methods.update(methods)

    if dex_count == 0:
        raise SystemExit("APK contains no DEX files")

    missing_classes = sorted(
        name for name, descriptor in REQUIRED_CLASSES.items() if descriptor not in found_classes
    )
    unresolved_legacy_facade = (
        LEGACY_DECORATOR_FACADE in referenced_types
        and LEGACY_DECORATOR_FACADE not in found_classes
    )
    unresolved_compose_ui_method = (
        COMPOSE_UI_APPLY_ON_DEACTIVATED_NODE_ASSERTION in referenced_methods
        and COMPOSE_UI_APPLY_ON_DEACTIVATED_NODE_ASSERTION not in found_methods
    )

    failures = []
    if missing_classes:
        failures.append("missing required DEX class(es): " + ", ".join(missing_classes))
    if REMEMBER_SAVEABLE_STATE_SAVER_METHOD not in found_methods:
        failures.append(
            "missing Compose Runtime rememberSaveable(stateSaver) method required by Navigation3; "
            "this APK can crash with NoSuchMethodError (use Compose Runtime 1.9.0 or newer)"
        )
    if unresolved_legacy_facade:
        failures.append(
            "DEX references the removed androidx.navigation3.runtime.NavEntryDecoratorKt "
            "facade without packaging its definition"
        )
    if unresolved_compose_ui_method:
        failures.append(
            "DEX references ComposeUiNode.Companion.getApplyOnDeactivatedNodeAssertion() "
            "without packaging its definition; check that every Compose library compiled against "
            "the same API-21-pinned Compose UI version as the app"
        )

    # Report any other unresolved Compose symbols as a diagnostic. Keep this non-fatal for now:
    # virtual calls can legally resolve through a superclass/interface, but static Kotlin facade
    # calls should have an exact DEX definition and can expose additional click-time ABI gaps.
    unresolved_compose_types = sorted(
        descriptor
        for descriptor in referenced_types
        if descriptor.startswith(COMPOSE_PACKAGE_PREFIXES) and descriptor not in found_classes
    )
    unresolved_compose_methods = sorted(
        method
        for method in referenced_methods
        if method[0].startswith(COMPOSE_PACKAGE_PREFIXES) and method not in found_methods
    )
    if unresolved_compose_types or unresolved_compose_methods:
        details = []
        details.extend(
            f"class {descriptor.decode('utf-8', errors='replace')}"
            for descriptor in unresolved_compose_types[:12]
        )
        details.extend(
            f"method {owner.decode('utf-8', errors='replace')}->{name.decode('utf-8', errors='replace')}"
            f"{signature.decode('utf-8', errors='replace')}"
            for owner, name, signature in unresolved_compose_methods[:20]
        )
        count = len(unresolved_compose_types) + len(unresolved_compose_methods)
        message = f"DEX references {count} Compose symbols without exact local definitions: " + " | ".join(details)
        annotation = message.replace("%", "%25").replace("\r", "").replace("\n", " ")
        print(f"::warning title=Compose DEX linkage diagnostics::{annotation}")
    else:
        print("::notice title=Compose DEX linkage diagnostics::No unresolved Compose class or method references detected.")

    if failures:
        message = "APK verification failed: " + "; ".join(failures)
        annotation = message.replace("%", "%25").replace("\r", "").replace("\n", " ")
        print(f"::error title=APK compatibility verification::{annotation}")
        raise SystemExit(message)

    print(
        "Verified Compose Runtime rememberSaveable(stateSaver) ABI, Navigation3 NavEntryDecorator, "
        "and Lifecycle Navigation3/Compose classes across APK DEX files; no unresolved ComposeUiNode "
        "deactivated-node assertion or legacy NavEntryDecoratorKt reference."
    )


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(f"Usage: {sys.argv[0]} <apk>")
    verify_apk(sys.argv[1])

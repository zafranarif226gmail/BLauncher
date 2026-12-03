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

ABI_PACKAGE_GROUPS = {
    "Compose": (
        b"Landroidx/compose/",
        b"Lorg/jetbrains/compose/",
    ),
    "Navigation3": (b"Landroidx/navigation3/",),
    "Lifecycle Navigation3": (b"Landroidx/lifecycle/viewmodel/navigation3/",),
    "NavigationEvent": (b"Landroidx/navigationevent/",),
}
ABI_PACKAGE_PREFIXES = tuple(
    prefix for prefixes in ABI_PACKAGE_GROUPS.values() for prefix in prefixes
)

# DEX invoke opcodes whose second code unit is a method_id. Quickened invoke opcodes
# store vtable indices instead, and invoke-custom stores a call-site id.
INVOKE_OPCODES = {
    0x6E: "virtual",
    0x6F: "super",
    0x70: "direct",
    0x71: "static",
    0x72: "interface",
    0x74: "virtual/range",
    0x75: "super/range",
    0x76: "direct/range",
    0x77: "static/range",
    0x78: "interface/range",
    0xF0: "object-init/range",
    0xFA: "polymorphic",
    0xFB: "polymorphic/range",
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
        if shift > 35:
            raise ValueError("Invalid DEX ULEB128 value")


def _instruction_width(code_units: list[int], offset: int) -> int:
    """Return the number of 16-bit code units occupied by a DEX instruction."""
    if offset >= len(code_units):
        raise ValueError("DEX instruction offset is out of bounds")
    first = code_units[offset]
    opcode = first & 0xFF

    # Packed-switch, sparse-switch, and fill-array-data payloads are inline data,
    # not executable instructions; their lengths are encoded in their headers.
    if opcode == 0 and first >> 8:
        payload_kind = first >> 8
        if payload_kind == 1:
            if offset + 2 > len(code_units):
                raise ValueError("Truncated DEX packed-switch payload")
            return 4 + code_units[offset + 1] * 2
        if payload_kind == 2:
            if offset + 2 > len(code_units):
                raise ValueError("Truncated DEX sparse-switch payload")
            return 2 + code_units[offset + 1] * 4
        if payload_kind == 3:
            if offset + 4 > len(code_units):
                raise ValueError("Truncated DEX fill-array payload")
            element_width = code_units[offset + 1]
            element_count = code_units[offset + 2] | (code_units[offset + 3] << 16)
            return 4 + (element_width * element_count + 1) // 2
        raise ValueError(f"Unknown DEX payload kind 0x{payload_kind:02x}")

    if opcode in (0x02, 0x05, 0x08):
        return 2
    if opcode in (0x03, 0x06, 0x09):
        return 3
    if opcode in (0x13, 0x15, 0x16, 0x19, 0x1A, 0x1C, 0x1F, 0x20, 0x22, 0x23,
                  0x29, *range(0x2D, 0x3E), *range(0x44, 0x73), *range(0x74, 0x79),
                  *range(0x90, 0xB0), *range(0xD0, 0xE3), *range(0xE3, 0xEC),
                  0xED, *range(0xF2, 0xF8), 0xFE, 0xFF):
        if opcode in (0x24, 0x25, 0x26, *range(0x6E, 0x73), *range(0x74, 0x79),
                      0xEE, 0xEF, 0xF0, 0xF8, 0xF9, 0xFC, 0xFD):
            return 3
        return 2
    if opcode in (0x14, 0x17, 0x1B, 0x2A, 0x2B, 0x2C):
        return 3
    if opcode in (0x18,):
        return 5
    if opcode in (*range(0x24, 0x27), *range(0x6E, 0x73), *range(0x74, 0x79),
                  0xEE, 0xEF, 0xF0, 0xF8, 0xF9, 0xFC, 0xFD):
        return 3
    if opcode in (0xFA, 0xFB):
        return 4

    # All other standard DEX opcodes used by Kotlin/Java code are one code unit.
    # Reserved/optimized opcodes are one unit unless their format is listed above.
    return 1


def _code_item_invocations(
    dex: bytes,
    code_offset: int,
    method_ids: list[tuple[bytes, bytes, bytes]],
    caller: tuple[bytes, bytes, bytes],
) -> dict[tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]]:
    """Read actual invoke instructions from a method's code_item."""
    if code_offset + 16 > len(dex):
        raise ValueError("DEX code item header is out of bounds")
    insns_size = struct.unpack_from("<I", dex, code_offset + 12)[0]
    insns_offset = code_offset + 16
    if insns_offset + insns_size * 2 > len(dex):
        raise ValueError("DEX code item instructions are out of bounds")
    code_units = list(struct.unpack_from(f"<{insns_size}H", dex, insns_offset)) if insns_size else []
    invocations: dict[
        tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]
    ] = {}

    offset = 0
    while offset < len(code_units):
        opcode = code_units[offset] & 0xFF
        if opcode in INVOKE_OPCODES:
            if offset + 1 >= len(code_units):
                raise ValueError("Truncated DEX invoke instruction")
            method_index = code_units[offset + 1]
            if method_index >= len(method_ids):
                raise ValueError("DEX invoke references an invalid method index")
            signature = method_ids[method_index]
            invocations.setdefault(signature, set()).add((INVOKE_OPCODES[opcode], caller))
        width = _instruction_width(code_units, offset)
        if width < 1 or offset + width > len(code_units):
            raise ValueError("Invalid or truncated DEX instruction")
        offset += width

    return invocations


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
) -> tuple[
    set[tuple[bytes, bytes, bytes]],
    dict[
        tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]
    ],
]:
    """Return exact method definitions and methods actually invoked by their code."""
    definitions: set[tuple[bytes, bytes, bytes]] = set()
    invocations: dict[
        tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]
    ] = {}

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
                code_offset, class_data_offset = read_uleb128(dex, class_data_offset)
                if method_index >= len(method_ids):
                    raise ValueError("DEX class data references an invalid method index")
                method_owner, method_name, method_descriptor = method_ids[method_index]
                if method_owner != type_descriptors[type_index]:
                    raise ValueError("DEX class data method owner does not match its class")
                definitions.add((method_owner, method_name, method_descriptor))
                if code_offset:
                    caller = (method_owner, method_name, method_descriptor)
                    for signature, callsites in _code_item_invocations(
                        dex, code_offset, method_ids, caller
                    ).items():
                        invocations.setdefault(signature, set()).update(callsites)

    return definitions, invocations


def dex_class_metadata(
    dex: bytes,
) -> tuple[
    set[bytes],
    set[bytes],
    set[tuple[bytes, bytes, bytes]],
    dict[
        tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]
    ],
]:
    """Return defined classes, referenced types, definitions, and actual method invocations."""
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

    defined_methods, invoked_methods = _method_definitions(
        dex, class_offset, class_count, type_descriptors, method_ids
    )
    return defined_classes, set(type_descriptors), defined_methods, invoked_methods


def verify_apk(apk_path: str, diagnose_linkage: bool = False) -> None:
    found_classes: set[bytes] = set()
    referenced_types: set[bytes] = set()
    invoked_methods: dict[
        tuple[bytes, bytes, bytes], set[tuple[str, tuple[bytes, bytes, bytes]]]
    ] = {}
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
            defined, referenced, methods, invoked = dex_class_metadata(apk.read(dex_name))
            dex_count += 1
            found_classes.update(defined)
            referenced_types.update(referenced)
            for signature, callsites in invoked.items():
                invoked_methods.setdefault(signature, set()).update(callsites)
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
        COMPOSE_UI_APPLY_ON_DEACTIVATED_NODE_ASSERTION in invoked_methods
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

    if diagnose_linkage:
        # The DEX type/method tables also contain inherited methods and unused optional types.
        # Diagnose only symbols present in actual invoke instructions; this avoids reporting every
        # declaration from the large AndroidX dependency graph as a false positive.
        unresolved_abi_types = sorted(
            {owner for owner, _, _ in invoked_methods
             if owner.startswith(ABI_PACKAGE_PREFIXES) and owner not in found_classes}
        )
        unresolved_abi_methods = sorted(
            method
            for method in invoked_methods
            if method[0].startswith(ABI_PACKAGE_PREFIXES) and method not in found_methods
        )
        if unresolved_abi_types or unresolved_abi_methods:
            suspect_methods = []
            for method in unresolved_abi_methods:
                owner, name, signature = method
                callsites = invoked_methods[method]
                kinds = {kind for kind, _ in callsites}
                high_risk = owner not in found_classes or bool(
                    kinds & {"static", "static/range", "direct", "direct/range", "object-init/range"}
                )
                if high_risk:
                    callers = sorted({
                        f"{caller_owner.decode('utf-8', errors='replace')}->{caller_name.decode('utf-8', errors='replace')}"
                        f"{caller_signature.decode('utf-8', errors='replace')}"
                        for _, (caller_owner, caller_name, caller_signature) in callsites
                    })
                    suspect_methods.append(
                        f"invoke[{','.join(sorted(kinds))}] "
                        f"{owner.decode('utf-8', errors='replace')}->{name.decode('utf-8', errors='replace')}"
                        f"{signature.decode('utf-8', errors='replace')} "
                        f"from {', '.join(callers[:3])}"
                    )

            groups = []
            for label, prefixes in ABI_PACKAGE_GROUPS.items():
                missing_classes = [
                    owner for owner in unresolved_abi_types if owner.startswith(prefixes)
                ]
                missing_methods = [
                    method for method in unresolved_abi_methods if method[0].startswith(prefixes)
                ]
                suspect_count = sum(
                    method[0] not in found_classes
                    or bool(
                        {kind for kind, _ in invoked_methods[method]}
                        & {"static", "static/range", "direct", "direct/range", "object-init/range"}
                    )
                    for method in missing_methods
                )
                groups.append(
                    f"{label}: {len(missing_classes)} invoked missing classes, "
                    f"{len(missing_methods)} invoked methods without exact definitions, "
                    f"{suspect_count} missing-owner/static/direct suspects"
                )
            print(
                "::warning title=AndroidX DEX linkage diagnostics::" + "; ".join(groups)
                + ". Virtual/interface methods without exact local declarations may be inherited."
            )
            if unresolved_abi_types or suspect_methods:
                details = [
                    f"missing invoked class {owner.decode('utf-8', errors='replace')}"
                    for owner in unresolved_abi_types
                ] + suspect_methods
                annotation = " | ".join(details[:100]).replace("%", "%25").replace("\r", "").replace("\n", " ")
                print(f"::warning title=AndroidX DEX linkage suspects::{annotation}")
        else:
            print("::notice title=AndroidX DEX linkage diagnostics::No unresolved Compose, Navigation3, or NavigationEvent method references are invoked by DEX code.")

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
    arguments = sys.argv[1:]
    diagnose_linkage = bool(arguments and arguments[0] == "--diagnose-linkage")
    if diagnose_linkage:
        arguments = arguments[1:]
    if len(arguments) != 1:
        raise SystemExit(
            f"Usage: {sys.argv[0]} [--diagnose-linkage] <apk>"
        )
    verify_apk(arguments[0], diagnose_linkage=diagnose_linkage)

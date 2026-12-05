# Draft upstream enquiry — not sent

Subject: Android ARM64 / Bionic source and licensing enquiry for VS 2.4.11 Krunch integration

We are investigating a genuine Android 11+ (API 30+) ARM64 port for Minecraft 1.20.1 / Forge 47.4.2 / Android Java 17. We are not trying to relabel desktop binaries or bypass native checks.

The VS release/2.4.11 source commit `9a09dd2609d482948f261a02c8103c1ba44ba5c1` pins Core `1.1.0+cf208d8b56`, `physics_api_krunch:1.0.0+69647b99c1` and `physics_api:1.0.0+e0c015f294`. Its public source tree has no gitlinks and does not contain the native physics implementation. The checked published Modrinth release is `pOkdwuUh`; its ARM64 Krunch ELF is linked for desktop glibc.

The matching Maven `physics_api_krunch` binary contains byte-for-byte matches of all five native payloads in the release. Its source classifier has 37 JVM source files (including JNI declarations/loader) but no native implementation/build source. Core API/internal source classifiers are available, but matching Core `impl` and `util` source classifiers returned 404. The six checked POMs have no licence or SCM declarations.

Static inspection found 141 Java native declarations and 131 defined JNI-name exports in each Linux ELF; 11 compound-shape-related declarations have no matching name export observed. We have not executed the engine and do not assume those declarations prove a desktop runtime failure; dynamic registration, unused APIs and call paths need clarification.

Could you clarify:

1. Which native engine/JNI revision and Core revision produced that artifact, including any native dependencies or code generators?
2. Is a genuine NDK/Bionic arm64-v8a build already available, with build provenance and matching JNI/Core API? If so, what minimum Android API and page sizes are supported?
3. If not, can the matching native implementation, JNI bridge/generator and build/dependency sources be made available under terms allowing an Android port? Is an upstream-maintained target, collaborator access, or a separate licence arrangement appropriate?
4. What are the modification, binary redistribution, corresponding-source, notices, asset and native dependency obligations for each component? What may be published as patches versus complete artifacts?
5. Which initialization/physics regression tests and expected ship/collision/force results should be used to preserve the existing mod API and behavior?

We will not publish an Android-compatible release until source/rights, build provenance, ELF/JNI closure, Forge startup and Android runtime/physics tests are established. We can share the reproducible audit/report without distributing restricted native binaries.

## Additional feasibility questions (draft, not sent)

- Issue 1978 describes Android Krunch/PhysX compilation as doable and later points to the CurseForge Minecraft Valdroid project. Is this an authorized Android engine build, a loader integration, or another mechanism? What are its official source/maintainer URLs, exact native build/source revisions and distribution terms?
- Which PhysX version/fork (and any other backend/static dependencies) produced the pinned Krunch binary? The public VS source exposes classic/PhysX/Jolt backend labels; which implementations and regression fixtures are actually available for this release?
- Can the matching Core binary remain unchanged with an Android JNI payload, or is a supported Core loader/build patch required? Is an upstream-owned build possible without public disclosure of restricted source?
- Can you supply direct-buffer layouts, JNI generator inputs, required native method coverage and expected non-dummy backend initialization/physics results?

## Legitimate next steps

- Use the official repository's maintainer-facing issue/discussion channels or the contact/developer community linked by upstream; do not send tokens, passwords or private source in chat.
- Prefer an upstream Android target or a licensed matching implementation over maintaining an incompatible replacement.
- If native implementation rights cannot be obtained, explicitly leave this port blocked. A fresh physics engine is a separate project, not evidence that Krunch has been rebuilt or existing APIs preserved.

No issue, email, licence acceptance, paid commitment or private-repository access change has been made by this draft.

# 2. Icon packs: contribution via an extension point

How a bundle declares that it provides an icon pack, so that the platform can list the installed
packs and apply the enabled ones. This decision covers the mechanism by which packs are
contributed, not how a pack assigns its icons.

## Status

Accepted.

## Context

Icon packs replace icons of installed bundles without changing these bundles. As agreed in
[discussion #2870](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870#discussioncomment-18747788),
packs come from different providers, such as the Platform, other projects or third parties, and
the user enables some of them and orders them by precedence. The
[`IImageURLModifier` hook](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4399)
lets one service rewrite every image URL that JFace loads, and the icon pack runtime is that
service. It needs to know which packs are installed, and the user needs to see them by name to
choose among them.

The requirements on the contribution mechanism are:

1. A pack bundle needs no code, so that contributors who create icons can provide a pack without
   writing Java.
2. The installed packs can be listed, e.g., on a preference page, without activating the pack
   bundles or loading classes from them.
3. What the user sees of a pack can be translated.

## Decision

Bundles declare icon packs as contributions to an extension point, and the runtime reads them
from the extension registry.

### Alternatives

**OSGi services, e.g., declarative services components.** Each pack registers a service that
describes it and provides its replacements, as
[proposed in the discussion](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870#discussioncomment-18799936).
This works without the Equinox extension registry and supports packs coming and going at runtime.

A component always needs an implementation class, though, so a pack bundle would either contain
code, against requirement 1, or reference a generic implementation of the runtime bundle, which
makes that implementation part of the contract between the runtime and every pack bundle.
Listing the packs requires the service component runtime to activate every pack bundle, against
requirement 2, and component properties have no localization of their own, against
requirement 3. Packs coming and going at runtime are of no use yet either, as images that
already exist are not reloaded, so packs only take effect after a restart.

**Manifest headers (OSGi extender pattern).** A pack bundle declares its pack by manifest headers:
its symbolic name as the ID, its localized name and description, and a custom header naming the
mapping file, as
[proposed in the review](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#discussion_r4809583352).
This meets requirements 1 to 3, works without the Equinox extension registry and needs no
`plugin.xml`. It ties a pack to its bundle, though:

- A bundle can provide only one pack, while the example bundle provides three.
- Renaming the bundle changes the pack ID stored in the preference and silently disables the pack.
- The bundle name doubles as the name by which users choose the pack.
- Further structure, such as a
  [light or dark variant](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#issuecomment-7280400949),
  a pack [extending another one](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#issuecomment-7334817195)
  or icon themes combining packs, would need custom header syntax that PDE does not validate,
  instead of optional attributes and elements in the schema.

## Consequences

- An icon pack bundle consists of an extension, a mapping file and icons, without any code.
- PDE validates contributions against the schema of the extension point.
- Icon packs depend on the Equinox extension registry. OSGi applications without it cannot
  contribute packs.
- OSGi services or manifest headers can be added as further sources of packs later, without
  changing how users enable and order packs.

## Related

- `IconPackRegistry` and `schema/iconPacks.exsd` in `org.eclipse.e4.ui.iconpacks`
- [docs/IconPacks.md](../IconPacks.md)
- Discussion <https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870>
- Pull request <https://github.com/eclipse-platform/eclipse.platform.ui/pull/4399>, the
  `IImageURLModifier` hook

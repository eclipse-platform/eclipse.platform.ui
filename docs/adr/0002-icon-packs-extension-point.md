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
service. It needs to know which packs are installed, and the user needs to see them by a
translated name to choose among them.

## Decision

Bundles declare icon packs as contributions to an extension point, and the runtime reads them
from the extension registry.

Icon packs are a theming mechanism for icons, as the existing themes are for colors and fonts
(`org.eclipse.ui.themes`) and for CSS styling (`org.eclipse.e4.ui.css.swt.theme`). These are
contributed via extension points, as are other declarative contributions in the Platform, such as
its application model fragments. Contributing icon packs the same way makes
them easy to understand and adopt for those who already provide such contributions.

### Alternatives

**OSGi services, e.g., declarative services components.** Each pack registers a service that
describes it and provides its replacements, as
[proposed in the discussion](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870#discussioncomment-18799936).
This works without the Equinox extension registry, lets the compiler check the structure of a
pack and supports packs coming and going at runtime.

A component always needs an implementation class, though. Either every pack contains code
compiled against a Java API of the runtime, which then has to stay compatible, or the components
reference a generic implementation of the runtime bundle, which makes that implementation and its
component properties the contract between the runtime and every pack bundle, without validation
by PDE. Names and descriptions can be translated by the implementation, as everywhere in Eclipse.
Packs coming and going at runtime are of no use yet either, as images that already exist are not
reloaded, so packs only take effect after a restart.

**Manifest headers (OSGi extender pattern).** A pack bundle declares its pack by manifest headers:
its symbolic name as the ID, its localized name and description, and a custom header naming the
mapping file, as
[proposed in the review](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#discussion_r4809583352).
This needs no code, works without the Equinox extension registry and needs no `plugin.xml`. It
ties a pack to its bundle, though:

- Renaming the bundle or moving the pack to another bundle changes the pack ID stored in the
  preference and silently disables the pack.
- The bundle name doubles as the name by which users choose the pack.
- Further structure, such as a
  [light or dark variant](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#issuecomment-7280400949),
  a pack [extending another one](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#issuecomment-7334817195)
  or icon themes combining packs, would need custom header syntax that PDE does not validate,
  instead of optional attributes and elements in the schema.

**Application model fragments (`fragment.e4xmi`).** Packs are elements of the E4 application
model, contributed by model fragments, as
[suggested in the review](https://github.com/eclipse-platform/eclipse.platform.ui/pull/4603#discussion_r4810447143).
This reuses an existing contribution mechanism, declared by the `org.eclipse.e4.workbench.model`
extension point or a `Model-Fragment` manifest header. The application model describes the
structure of the workbench, such as windows, parts and commands, though, while icon packs, like
CSS themes, style it and are not part of that structure. A pack element would extend the API of
the application model, and the installed packs would be persisted with the workbench, in addition
to the preference that enables and orders them.

## Consequences

- An icon pack bundle consists of an extension, a mapping file and icons, without any code.
- Listing the installed packs reads registry data only and activates no pack bundle.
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

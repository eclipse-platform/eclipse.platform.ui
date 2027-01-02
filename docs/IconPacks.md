# Icon Packs

> **Internal:** icon pack support is a first increment and not API.
> The extension point, the mapping format and the preference may change or be removed in any release without notice.

Icon packs replace icons of installed bundles without changing these bundles.
They can be provided by the providers of the bundles themselves or by third parties, and they can be combined.
The concept is discussed in [eclipse.platform.ui#2870](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870).

## Using icon packs

Icon packs are enabled and ordered on the preference page _General > Appearance_. Changes take effect after a restart.

- If more than one enabled pack replaces the same icon, the pack that comes first in the list wins.
- Icons that no enabled pack replaces keep their original appearance.
- Packs do not need to know each other, so a user can, for example, combine a pack for the Platform with a pack in a
  different style for an extension for which no pack in the Platform's style exists.
- A pack made for light or dark themes is only applied while a theme with that appearance is active.
  Enabling the light and the dark variant of a pack together lets the icons follow the theme after a restart.

The enabled packs are stored per workspace in the preference `enabledIconPacks` of the node
`org.eclipse.e4.ui.iconpacks`, a comma-separated list of icon pack IDs ordered by precedence.
A product can enable icon packs by default via its `plugin_customization.ini`:

```properties
org.eclipse.e4.ui.iconpacks/enabledIconPacks=org.example.iconpack.flat,org.example.iconpack.pink
```

## Providing an icon pack

An icon pack is an ordinary bundle containing the replacement icons, a mapping file and an extension to
`org.eclipse.e4.ui.iconpacks.iconPacks`:

```xml
<extension point="org.eclipse.e4.ui.iconpacks.iconPacks">
   <iconPack
         id="org.example.iconpack.flat"
         name="Flat Icons"
         description="Flat icons for the Eclipse Platform UI"
         mapping="iconpack.properties">
   </iconPack>
</extension>
```

The mapping file is in properties format.
Each key identifies an original icon by the symbolic name of the bundle containing it and its path inside that bundle,
preferably without the file extension.
Each value is the path of the replacement icon inside the icon pack bundle:

```properties
org.eclipse.ui/icons/full/etool16/copy_edit = icons/copy.svg
org.eclipse.ui/icons/full/etool16/paste_edit = icons/paste.svg
org.eclipse.jface/icons/full/message_error = icons/error.svg
```

- One pack may replace icons of any number of bundles, and one bundle may define several packs.
- One replacement icon may be used for several original icons.
- The replacement may have a different format than the original icon, e.g., an SVG icon may replace a PNG icon.
- A key without file extension matches the icon in all formats its bundle provides, e.g., both `copy_edit.png` and
  `copy_edit.svg`, and keeps matching when the bundle changes the format of an icon.
  A key with file extension matches only that file, e.g., to replace one format of an icon differently.
  Within a pack, it takes precedence over the key without extension, while across packs the first enabled pack that
  replaces an icon wins either way.
- The optional `appearance` attribute, `light` or `dark`, restricts a pack to themes with that appearance, as
  declared by the `isDarkTheme` attribute of the theme.
  A pack without it is applied with every theme.
- HiDPI variants of PNG replacements (`@2x`, `@1.5x`) are found next to the replacement icon.
- For icons that are loaded relative to a class, e.g., with `ImageDescriptor.createFromFile(Class, String)`, the path
  is relative to the bundle class path, which for most bundles is the bundle root.
- Keys are written in properties syntax, so `:`, `=` and whitespace in paths must be escaped with a backslash.

To try out how icon packs are combined, see the three small packs with overlapping icons in
`examples/org.eclipse.ui.examples.iconpacks`.

## How it works

The `org.eclipse.e4.ui.iconpacks` bundle registers an `IImageURLModifier` service, which the E4 workbench installs in
JFace.
Whenever JFace loads an image from a URL, the service maps the URL to the original icon and returns the replacement
of the first enabled pack that replaces it.
`platform:/plugin/`, `platform:/fragment/`, `bundleentry:` and `bundleresource:` URLs are supported, which covers
icons of commands, views, editors, the E4 application model and images created with
`ImageDescriptor.createFromFile(Class, String)`.
As the workbench installs only the highest ranked `IImageURLModifier`, a bundle that registers its own modifier with a
higher ranking than the default replaces this service, and icon packs are then not applied.

## Design decisions

- [ADR 2: contribution via an extension point](adr/0002-icon-packs-extension-point.md)
- [ADR 3: mapping of replacement icons in a properties file](adr/0003-icon-packs-mapping-file.md)

## Limitations

- Changes, including a switch between a light and a dark theme, take effect after a restart, as images that have
  already been created are not reloaded.
- Images that are not loaded via a JFace `ImageDescriptor` from a URL are not replaced.
  This applies, for example, to images created directly with SWT and images in help and documentation pages.
- Images that are loaded before a workspace is selected keep their original appearance.
  Shared images created then, e.g., JFace dialog images shown in the workspace launcher, are not reloaded, but may
  show the replacement at zoom levels at which they are first rendered later, e.g., on a monitor with a different
  scaling.
- The enabled packs are only read once the workspace location is set, so applications that define a workspace location
  but never set it, or that run without one (`-data @none`), do not apply icon packs.
- Icons are identified by the bundle named in the URL they are loaded from.
  Icons of a fragment are identified by the fragment when they are loaded via `FileLocator`, `Bundle.getEntry` or
  `platform:/fragment/`, and by the host when they are loaded via `platform:/plugin/<host>/` (e.g., icons located
  with `ResourceLocator.imageDescriptorFromBundle(String, String)` or `AbstractUIPlugin.imageDescriptorFromPlugin`)
  or relative to a class.
  A pack that replaces icons of a fragment therefore lists both keys.

For products that fully control their content, replacing resources with the Equinox transforms hook remains an
alternative, see `examples/org.eclipse.ui.examples.iconpack`.

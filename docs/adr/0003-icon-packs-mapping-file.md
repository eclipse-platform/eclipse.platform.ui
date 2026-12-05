# 3. Icon packs: mapping of replacement icons in a properties file

How an icon pack assigns its replacement icons to the original icons they replace. This decision
covers the format of that assignment, not how a pack is contributed.

## Status

Accepted.

## Context

An original icon is identified by the symbolic name of the bundle containing it and its path
inside that bundle, as `platform:/plugin/<bundle>/<path>` expresses. The runtime maps every image
URL it sees to such a key, so a pack needs to state, for each key it replaces, which of its own
icons to use instead.
[Discussion #2870](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870#discussioncomment-18747788)
left open whether this is done by a path convention or by an explicit mapping. The requirements
are:

1. A replacement can have a different file name and format than the original, e.g., an SVG icon
   replacing a GIF icon.
2. One replacement can replace several originals, as different bundles often contain their own
   copies of icons for the same concept, such as delete or search.
3. A pack can replace icons of any number of bundles and can have hundreds of entries.
4. The mapping can be generated, e.g., from the data of the project designing the icons, and
   reviewed as text.

## Decision

The `mapping` attribute of an icon pack names a file in Java properties format inside the pack
bundle. Each key is an original icon as `<bundle symbolic name>/<path in bundle>`, and each value
is the path of the replacement icon inside the pack bundle:

```properties
org.eclipse.ui/icons/full/etool16/copy_edit = icons/copy.svg
org.eclipse.ui/icons/full/etool16/paste_edit = icons/paste.svg
```

A key without the file extension of the original icon, as recommended and shown above, matches the
icon in every format, so `copy_edit` covers both `copy_edit.png` and `copy_edit.svg`. Bundles often
provide an icon in several formats side by side, e.g., the PNG icons kept next to the SVG icons
added later, and code outside the bundle may still load an older format, so a key including the
extension would replace the icon only where it is loaded in that format, and would silently stop
matching when the bundle changes the format of an icon. A key with extension remains possible for
replacing one format of an icon differently. Within a pack, it takes precedence over the key
without extension; across packs, the first enabled pack that replaces an icon wins either way, so
that the order of the packs alone decides between them.

Keys of icons loaded relative to a class are relative to the bundle class path, as that is the
path in the URL JFace loads them from.

### Alternatives

**A path convention.** The pack bundle contains each replacement at a path that encodes the
original, e.g., `res/<bundle>/<path>`, so no mapping has to be maintained. A replacement then
has to have the same name and format as the original, against requirement 1, and has to be
duplicated for every original it replaces, against requirement 2.

**JSON.** A JSON file can structure the mapping more freely, e.g., by listing for each
replacement the originals it replaces, which suits requirement 2. No bundle of the Platform UI
parses JSON, so the runtime would add a third-party parser such as Gson to the RCP feature.
Mappings that icon projects keep as JSON can instead be converted into the chosen format by a
script.

**Elements in the extension.** Each replacement is an `<icon original="..." replacement="..."/>`
element of the `iconPack` element. PDE would validate the entries against the schema, but
`plugin.xml` would grow by hundreds of elements per pack, against requirement 3, and the
extension point would have to be changed to change the format.

**Keys always including the file extension.** Each format of an icon is mapped separately. Hundreds
of icons exist in several formats in the Platform repositories, so a pack would have to list every
format to replace an icon consistently, and would miss formats added later.

**File extension always ignored.** Keys with and without extension match all formats. This needs a
rule for a pack listing both `copy_edit.png` and `copy_edit.svg` with different replacements, and
makes replacing one format differently impossible.

**Mapping in Java code.** A pack defines its replacements as Java objects, each referencing an
original icon by bundle and path, as
[proposed in the discussion](https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870#discussioncomment-18799936).
The compiler checks the structure of the mapping, and code could combine further ways of
assigning replacements, e.g., by patterns. The bundles and paths remain strings, though, so wrong
references are not found by the compiler either. A generated mapping needs a Java build, and the
Java API of the runtime it is compiled against has to stay compatible. Such a mapping can still
be added later as a further source of packs.

**Icons as Java API.** Bundles declare their icons as Java objects, and a pack defines its
replacements by referencing these objects, as also proposed in the discussion. This gives
compile-time references to icons and would allow replacing icons on widgets at runtime. It needs
new public API in every bundle whose icons are replaced, and icons not declared this way would
still need the mapping by bundle and path, so this is a separate topic of its own rather than a
replacement of the mapping.

## Consequences

- An entry is one line, so a mapping can be generated, diffed and reviewed easily.
- A pack has at most one replacement per original and format. If a key occurs more than once,
  the properties format silently keeps the last value.
- A key copied with its extension from where an icon is declared matches only that format. The
  documentation and examples therefore use keys without extension.
- `:`, `=` and whitespace separate keys from values in properties syntax, so they have to be
  escaped with a backslash in paths. In particular, keys cannot be written as
  `platform:/plugin/...` URLs.
- Paths of class-relative icons differ from their paths in the source tree, e.g.,
  `org.eclipse.jface/org/eclipse/jface/action/images/stop.svg` instead of a path below
  `src/`.
- Entries whose replacement icon does not exist are logged and ignored, so the pack's key without
  extension, if any, the next enabled pack or the original icon is used.

## Related

- `IconPack#loadReplacements`, `IconKey` in `org.eclipse.e4.ui.iconpacks`
- [docs/IconPacks.md](../IconPacks.md)
- Discussion <https://github.com/eclipse-platform/eclipse.platform.ui/discussions/2870>

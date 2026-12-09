# Example for combining icon packs

This example contributes three small icon packs via the `org.eclipse.e4.ui.iconpacks.iconPacks` extension point. They
deliberately replace overlapping sets of icons so that you can try out how enabled icon packs are combined and how
conflicts between them are resolved.

| Icon            | Example: Red | Example: Green | Example: Blue |
|-----------------|:------------:|:--------------:|:-------------:|
| Save            |      x       |                |               |
| Copy            |      x       |       x        |               |
| Paste           |      x       |       x        |       x       |
| Search          |      x       |                |       x       |
| Problems view   |              |       x        |               |
| Outline view    |              |       x        |       x       |
| Properties view |              |                |       x       |

The icons are recolored versions of the
[eclipse-dual-tone](https://github.com/eclipse-platform/ui-best-practices/tree/main/iconpacks/eclipse-dual-tone)
icons, so it is easy to spot which pack an icon comes from.

## Trying it out

1. Launch an Eclipse application that includes this bundle, e.g., a runtime workbench from your IDE.
2. Open the drop-down of the _Example Icon Packs_ button in the main toolbar, the one with three overlapping colored
   squares, and select a combination of the example packs. The workbench restarts, as icon packs take effect at
   startup. Clicking the button itself switches to the next combination.
3. To combine the packs freely, also with other installed packs, open _Preferences > General > Appearance_, select
   and order the icon packs, apply and restart.

For each icon, the first enabled pack in the combination that replaces it wins. Icons that no enabled pack replaces
keep their original appearance. For example:

- _Red, Green, Blue_: Save, Copy, Paste and Search are red, the Problems and Outline views are green, and the
  Properties view is blue.
- _Blue, Green, Red_: Paste, Search and the Outline and Properties views are blue, Copy and the Problems view are
  green, and Save is red.
- _Green_ only: Copy, Paste and the Problems and Outline views are green, all other icons are original.

The drop-down stores the enabled packs in the workspace preference that the icon pack runtime reads. Without it, you
can enable the packs by launching with the program argument `-pluginCustomization <path to file>`, where the file
contains the enabled packs in the order of their precedence:

```properties
org.eclipse.e4.ui.iconpacks/enabledIconPacks=org.eclipse.ui.examples.iconpacks.red,org.eclipse.ui.examples.iconpacks.green,org.eclipse.ui.examples.iconpacks.blue
```

The packs can also be combined with any other installed icon pack. Put an example pack in front of it to see that the
example's icons override the other pack's icons, while all other icons still come from the other pack.

## Defining an icon pack

An icon pack is a bundle that contains the replacement icons, a mapping file and an extension. It needs no code: the
Java code of this example only implements the drop-down to switch between the packs.

```xml
<extension point="org.eclipse.e4.ui.iconpacks.iconPacks">
   <iconPack
         id="org.eclipse.ui.examples.iconpacks.red"
         name="Example: Red"
         description="Red icons for Save, Copy, Paste and Search"
         mapping="red.properties">
   </iconPack>
</extension>
```

The mapping file is in properties format. Each key identifies an original icon by the symbolic name of the bundle
containing it and its path inside that bundle, without file extension so that it matches all formats of the icon, and
each value is the path of the replacement icon inside the icon pack bundle:

```properties
org.eclipse.ui/icons/full/etool16/save_edit = icons/red/save.svg
```

One bundle can define several icon packs, and one icon pack can replace icons of any number of bundles.

A product can enable icon packs by default via its `plugin_customization.ini`:

```properties
org.eclipse.e4.ui.iconpacks/enabledIconPacks=org.eclipse.ui.examples.iconpacks.red,org.eclipse.ui.examples.iconpacks.blue
```

For products that fully control their content, replacing icons with the Equinox transforms hook remains an
alternative, see the `org.eclipse.ui.examples.iconpack` example.
